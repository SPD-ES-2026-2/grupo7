# 1.1 Introdução

## 1.1.1 Problema

Um modelo de aprendizado de máquina quase nunca sai de um único treino. Antes de chegar a um resultado aproveitável, o cientista de dados roda dezenas de execuções, trocando algoritmos, parâmetros e versões dos dados, e compara as métricas de cada uma. Só algumas viram um modelo usado de fato, e mesmo esse modelo continua mudando: é retreinado quando os dados mudam, passa por uma fase de validação e, mais tarde, é substituído por outro.

Quando esse histórico fica espalhado por notebooks, planilhas e pastas com nomes como `modelo_final_v2`, três perguntas básicas ficam sem resposta confiável:

- **Qual versão está em produção?** Se o estágio de cada versão não está registrado, a resposta depende de quem fez a implantação.
- **Com quais dados ela foi treinada?** Um arquivo de dados pode ser sobrescrito mantendo o mesmo nome. Sem uma identificação do conteúdo, não dá para saber se o dataset de hoje é o mesmo usado no treino.
- **De qual execução veio este artefato?** Sem o vínculo entre a versão publicada e o treino que a gerou, o resultado não pode ser reproduzido nem comparado com as tentativas descartadas.

Sculley et al. (2015) observam que, em sistemas de aprendizado de máquina, as dependências de dados custam mais caro que as de código, porque são mais difíceis de rastrear. Ferramentas como o ModelDB (VARTAK et al., 2016) e o MLflow (ZAHARIA et al., 2018) surgiram para enfrentar esse problema, registrando os parâmetros, as métricas e os artefatos de cada execução.

Este trabalho trata de registrar o ciclo de vida de um modelo de ponta a ponta. De um lado fica o histórico detalhado dos experimentos de cada cientista de dados. Do outro, um **catálogo compartilhado** de modelos, versões e datasets, no qual cada versão aponta para a execução que a gerou, para os dados que usou (identificados pelo *hash* do arquivo) e para o seu estágio atual: NENHUM, STAGING, PRODUCTION ou ARCHIVED.

## 1.1.2 Solução proposta

O sistema se chama **MLRegistry**. Ele não treina modelos: registra treinos feitos fora dele. Para dar concretude aos exemplos, o trabalho usa um cenário de comércio eletrônico. Um gerador produz dados sintéticos de clientes, produtos, pedidos e itens de pedido, gravados em arquivos Apache Parquet, e os modelos registrados vêm desse cenário: um classificador de cancelamento de clientes (*churn*), uma regressão de receita mensal e uma segmentação de clientes.

A solução tem três partes:

1. **Aplicativo desktop (JavaFX + SQLite).** O cientista de dados cadastra projetos, experimentos e execuções de treino, com parâmetros, métricas, datasets usados e o endereço do artefato gerado. Os dados ficam em um banco SQLite local.
2. **API de catálogo (Spring Boot + MongoDB).** Guarda os modelos, as versões e os datasets compartilhados pela equipe, valida as mudanças de estágio de cada versão e tem sua interface documentada em OpenAPI.
3. **Integrador (Apache Camel + Redis Pub/Sub).** Quando o cientista promove uma execução a versão de modelo no desktop, um evento é publicado no Redis. O integrador converte o evento para um modelo canônico e registra a versão no catálogo.

```mermaid
flowchart LR
    G["Gerador de dados<br/>(Python)"] -->|arquivos .parquet| D["Desktop<br/>JavaFX + SQLite"]
    D -->|eventos JSON| R[("Redis<br/>Pub/Sub")]
    R --> I["Integrador<br/>Apache Camel"]
    I -->|registra versões| A["API de catálogo<br/>Spring Boot"]
    A --> M[("MongoDB")]
```

## 1.1.3 Por que um banco relacional e um banco de documentos

As duas pontas do sistema guardam dados com formatos diferentes, e cada uma usa o banco que combina com o seu.

O histórico de experimentos é estruturado e cheio de dependências: um projeto tem experimentos, cada experimento tem execuções e cada execução tem parâmetros e métricas. Uma métrica sem a execução correspondente é um dado inútil, então a integridade referencial importa. Esse histórico pertence a um único usuário e precisa funcionar sem servidor. O SQLite atende aos dois pontos: é um banco relacional com transações, embutido na própria aplicação e guardado em um único arquivo.

O catálogo tem outra forma. As métricas de uma versão variam com a tarefa: um classificador é avaliado por AUC e F1, uma regressão por RMSE, uma segmentação pelo coeficiente de silhueta. Cada versão também referencia vários datasets, cada um com um papel (treino, validação ou teste). No desktop, as métricas ficam numa tabela no formato chave-valor, o que funciona porque elas são sempre lidas a partir de uma execução e as chaves estrangeiras garantem a integridade. No catálogo, o uso é outro: uma versão é lida e gravada inteira, com métricas, parâmetros e datasets, e as consultas filtram versões de modelos diferentes por estágio e por métrica. Num banco relacional, montar uma versão exigiria juntar três tabelas, e listar as versões em produção com AUC acima de 0,9 exigiria uma junção filtrada sobre a tabela de métricas. Num banco de documentos, cada versão é um documento só, gravado de uma vez:

```json
{
  "_id": "ver-003",
  "modeloId": "mdl-001",
  "numero": 3,
  "estagio": "PRODUCTION",
  "metricasResumo": { "auc": 0.91, "f1": 0.84 },
  "datasets": [
    { "id": "ds-12", "nome": "clientes", "versao": "2.1", "papel": "TREINO" }
  ]
}
```

e a mesma consulta no MongoDB fica assim:

```javascript
db.versoes.find({ estagio: "PRODUCTION", "metricasResumo.auc": { $gt: 0.9 } })
```

Uma tarefa nova, com métricas novas, não exige nenhuma mudança de esquema.

Essa divisão é um caso de **persistência poliglota** (SADALAGE; FOWLER, 2012). O SQLite é a fonte de verdade do histórico de experimentos, incluindo as execuções descartadas, e o MongoDB guarda apenas o que foi promovido ao catálogo.

## 1.1.4 Justificativa

Ter dois bancos tem um preço: eles precisam concordar entre si. Uma versão no catálogo tem de apontar para a execução que a originou no SQLite, embora os dois bancos usem identificadores de tipos diferentes (inteiros sequenciais no SQLite, identificadores de texto no MongoDB) e o número de uma execução só seja único dentro de cada instalação do desktop. Se o próprio desktop gravasse nos dois bancos, a regra de sincronização ficaria misturada à lógica das telas, e uma falha no meio da gravação deixaria um banco com a versão e o outro sem ela.

O trabalho se justifica por resolver essa consistência com padrões de integração consolidados (HOHPE; WOOLF, 2003). O desktop não grava no MongoDB: a cada promoção, ele apenas publica um evento. Esse evento segue um **modelo canônico**, que não depende do formato de nenhum dos bancos. O integrador processa cada evento de forma **idempotente** (receber o mesmo evento duas vezes não cria uma versão duplicada) e, quando o processamento falha, tenta de novo e, esgotadas as tentativas, envia o evento para uma fila de mensagens com erro (*dead-letter queue*). O **mapeamento de identificadores** fica nos dois bancos: a versão guarda a sua origem (a instalação do desktop e o número da execução), e a promoção no SQLite recebe de volta o identificador e o estágio da versão no catálogo.

## 1.1.5 Motivação

Do ponto de vista de quem usa, o MLRegistry dá à equipe uma resposta única sobre o que está em produção e com quais dados. O *hash* SHA-256 de cada arquivo Parquet, gravado no catálogo, permite verificar se um dataset mudou desde o treino. A API só aceita as transições de estágio previstas (uma versão arquivada, por exemplo, não volta para produção), o que impede o catálogo de chegar a um estado sem sentido.

Do ponto de vista acadêmico, o projeto reúne num mesmo sistema temas que a disciplina costuma tratar em separado: mapeamento objeto-relacional com JPA sobre SQLite, modelagem de documentos no MongoDB, mensageria assíncrona, integração entre bancos heterogêneos e documentação de uma API REST com OpenAPI, tudo com testes automatizados e trabalho registrado em issues e pull requests.

## 1.1.6 Organização do documento

A seção 1.2 apresenta os trabalhos relacionados. A seção 2 traz os objetivos e as tecnologias usadas. A seção 3 mostra como as tarefas foram organizadas e o cronograma. A seção 4 cobre a modelagem: o modelo relacional do desktop, o modelo de documentos do catálogo, o modelo canônico dos eventos e os diagramas de componentes e de sequência. A seção 5 trata da documentação do código e da API, e a seção 6, dos testes.

## Referências

HOHPE, Gregor; WOOLF, Bobby. **Enterprise integration patterns**: designing, building, and deploying messaging solutions. Boston: Addison-Wesley, 2003.

SADALAGE, Pramod J.; FOWLER, Martin. **NoSQL distilled**: a brief guide to the emerging world of polyglot persistence. Upper Saddle River: Addison-Wesley, 2012.

SCULLEY, D. et al. Hidden technical debt in machine learning systems. In: ADVANCES IN NEURAL INFORMATION PROCESSING SYSTEMS, 28., 2015, Montreal. **Proceedings** [...]. Red Hook: Curran Associates, 2015. p. 2503-2511.

VARTAK, Manasi et al. ModelDB: a system for machine learning model management. In: WORKSHOP ON HUMAN-IN-THE-LOOP DATA ANALYTICS, 2016, San Francisco. **Proceedings** [...]. New York: ACM, 2016.

ZAHARIA, Matei et al. Accelerating the machine learning lifecycle with MLflow. **IEEE Data Engineering Bulletin**, v. 41, n. 4, p. 39-45, dez. 2018.
