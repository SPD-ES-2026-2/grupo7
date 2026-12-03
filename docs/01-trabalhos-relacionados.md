# 1.2 Trabalhos relacionados

Esta seção reúne trabalhos sobre três temas que sustentam o projeto: a gestão de modelos de aprendizado de máquina na pesquisa, as ferramentas de registro de modelos e de versionamento de dados, e a consistência entre bancos numa arquitetura de persistência poliglota. Ao final, indica-se como o MLRegistry se posiciona em relação a eles.

## 1.2.1 Gestão de modelos de aprendizado de máquina

**Vartak et al. (2016)** definem a gestão de modelos como o problema de rastrear, guardar e indexar um grande número de modelos, para que depois eles possam ser compartilhados, consultados e analisados. O ModelDB, proposto pelos autores, registra os modelos a partir do ambiente em que o cientista de dados já trabalha: bibliotecas cliente para o scikit-learn e o spark.ml enviam ao servidor os pipelines, os hiperparâmetros, as métricas de qualidade e, se for o caso, os dados de treino e de teste. O servidor guarda os pipelines num banco relacional e usa um mecanismo de armazenamento próprio para guardar e indexar os modelos, o que já é uma separação do armazenamento pelo tipo de dado. Uma interface web permite comparar modelos e pipelines. O foco do ModelDB é a análise dos experimentos: o artigo não trata do estágio de uma versão nem da sua implantação.

**Zaharia et al. (2018)** apresentam o MLflow, uma plataforma aberta para o ciclo de vida de aprendizado de máquina, organizada em três componentes: o registro de execuções (*MLflow Tracking*), o empacotamento de código para execuções reprodutíveis (*MLflow Projects*) e um formato de modelo que pode ser implantado em ferramentas diferentes (*MLflow Models*). O registro de modelos, descrito na próxima subseção, foi incorporado à ferramenta depois do artigo.

**Schelter et al. (2018)**, pesquisadores da Amazon, partem de casos de uso de aprendizado de máquina em produção e discutem os desafios conceituais, de engenharia e de processamento de dados que aparecem na gestão dos modelos. Os autores apontam a falta de um entendimento consolidado sobre esses desafios e sobre boas práticas para enfrentá-los.

Os três trabalhos tratam principalmente do registro e da análise dos experimentos. O desktop do MLRegistry cobre um terreno parecido (execuções, parâmetros, métricas e datasets usados), mas por cadastro manual e num banco SQLite local, já que o objetivo do trabalho é a persistência, e não a instrumentação das bibliotecas de aprendizado de máquina.

## 1.2.2 Registros de modelos e versionamento de dados

**MLflow Model Registry.** O registro de modelos do MLflow guarda cada modelo registrado com suas versões, aliases, tags e outros metadados, e cada versão aponta para a execução ou o notebook que a gerou (MLFLOW, 2025a). Por muito tempo, cada versão teve um estágio entre None, Staging, Production e Archived, o mesmo conjunto adotado pelo MLRegistry. Desde a versão 2.9.0, os estágios estão obsoletos e devem ser removidos numa versão futura. No lugar deles, a documentação recomenda tags e aliases, que são nomes mutáveis apontando para uma versão, como `champion` (MLFLOW, 2025b). Os metadados das execuções e do registro ficam num banco relacional acessado pelo SQLAlchemy (SQLite, que é o padrão, PostgreSQL, MySQL ou SQL Server), e o registro de modelos só funciona com esse armazenamento em banco. Os artefatos, como os pesos dos modelos, vão para um armazenamento separado (MLFLOW, 2025c). O MLflow também registra os datasets usados em cada execução, identificados por um resumo (*digest*) calculado automaticamente (MLFLOW, 2025d).

**Amazon SageMaker Model Registry.** O serviço da AWS agrupa as versões de um modelo em grupos de pacotes de modelo (*model package groups*). Em vez de estágios, cada versão tem um status de aprovação: `PendingManualApproval`, `Approved` ou `Rejected`. A aprovação de uma versão pode disparar a sua implantação por um fluxo de integração contínua (AMAZON WEB SERVICES, 2026). É um exemplo de ciclo de vida voltado à decisão de implantar, oferecido como serviço gerenciado na nuvem.

**DVC (*Data Version Control*).** O DVC versiona dados e modelos junto com o código, no Git. Para cada arquivo ou pasta acompanhado, ele grava no repositório um arquivo `.dvc` pequeno com o *hash* MD5 do conteúdo (DVC, 2026a). Os dados em si vão para um cache endereçado pelo conteúdo: dois arquivos iguais, mesmo com nomes diferentes, ocupam uma só cópia (DVC, 2026b).

O MLRegistry segue duas ideias desses trabalhos. Como o DVC e o MLflow, identifica os dados pelo conteúdo: o desktop calcula o *hash* SHA-256 de cada arquivo Parquet, e o catálogo guarda esse *hash* junto com o nome, a versão, o caminho e o número de linhas, mas não os dados. Do MLflow, adota o conjunto de estágios de uma versão.

## 1.2.3 Persistência poliglota e consistência entre bancos

**Sadalage e Fowler (2012)** chamam de persistência poliglota o uso de tecnologias de armazenamento diferentes numa mesma aplicação, cada uma para o tipo de dado a que melhor se adapta. A seção 1.1.3 usa esse conceito para justificar o SQLite no desktop e o MongoDB no catálogo. A consequência prática é a necessidade de manter os dois bancos coerentes entre si.

**Hohpe e Woolf (2003)** catalogam padrões de integração por mensagens. O MLRegistry usa quatro deles:

- o canal publicar-assinar (*Publish-Subscribe Channel*), implementado com o Redis Pub/Sub;
- o modelo canônico de dados (*Canonical Data Model*), que é o evento `VersaoPromovida` da seção 4.4;
- o receptor idempotente (*Idempotent Receiver*), garantido pela chave `(instalacaoId, execucaoId)`;
- o canal de mensagens mortas (*Dead Letter Channel*), que é a fila `mlregistry.dlq` da entrega final.

**Richardson (2018)** descreve a caixa de saída transacional (*Transactional Outbox*). Em vez de gravar no banco e publicar no *broker* em duas operações independentes, o serviço grava a mensagem numa tabela do próprio banco, na mesma transação da mudança de negócio, e a publicação acontece depois. A tabela `promocao` do desktop segue essa ideia. O evento é gravado no SQLite como PENDENTE e só passa a ENVIADO quando algum assinante o recebe. Se ninguém recebe, a entrega final o reenvia mais tarde com o mesmo `eventoId`, o que contorna o fato de o Redis Pub/Sub não guardar mensagens.

## 1.2.4 Posicionamento deste trabalho

As ferramentas revisadas dão ênfase ao registro automático dos experimentos (ModelDB e MLflow), à aprovação para implantação num serviço de nuvem (SageMaker) ou ao versionamento dos dados no Git (DVC). O MLRegistry não pretende competir com elas como produto. Ele reproduz, em escala reduzida, a função central de um registro de modelos para estudar a persistência. O que o distingue é separar o histórico de cada cientista de dados, local e sem servidor, do catálogo compartilhado pela equipe, em bancos de modelos diferentes, e tratar de forma explícita a consistência entre eles.

| Aspecto | Trabalhos revisados | Este trabalho |
|---|---|---|
| Registro das execuções | Automático, por bibliotecas cliente (ModelDB e MLflow) | Cadastro no desktop, em SQLite local, sem servidor |
| Ciclo de vida da versão | Estágios, hoje obsoletos, ou aliases (MLflow); status de aprovação (SageMaker) | Quatro estágios, com as transições validadas pela API (HTTP 422 fora do ciclo) |
| Identificação dos dados | *Hash* do conteúdo (MD5 no DVC, *digest* no MLflow) | *Hash* SHA-256 do arquivo Parquet, guardado no catálogo |
| Armazenamento dos metadados | Um banco relacional para as execuções e o registro (MLflow); banco relacional para os pipelines e armazenamento próprio para os modelos (ModelDB) | SQLite para o histórico e MongoDB para o catálogo |
| Consistência entre bancos | Fora do escopo das ferramentas | Evento canônico, caixa de saída transacional e integrador idempotente |

Manter os estágios, embora o MLflow os tenha tornado obsoletos, é uma escolha didática. A regra de transição é uma restrição de integridade do catálogo que a API precisa garantir, e é justamente isso que o trabalho quer exercitar. Os aliases do MLflow são mais flexíveis, mas, por serem apenas nomes que apontam para versões, não impõem uma ordem entre elas.

## Referências

AMAZON WEB SERVICES. **Update the approval status of a model**. Amazon SageMaker AI Developer Guide. [*S. l.*], 2026. Disponível em: https://docs.aws.amazon.com/sagemaker/latest/dg/model-registry-approve.html. Acesso em: 2 dez. 2026.

DVC. **.dvc files**. [*S. l.*], 2026a. Disponível em: https://dvc.org/doc/user-guide/project-structure/dvc-files. Acesso em: 2 dez. 2026.

DVC. **Internal files**. [*S. l.*], 2026b. Disponível em: https://dvc.org/doc/user-guide/project-structure/internal-files. Acesso em: 2 dez. 2026.

HOHPE, Gregor; WOOLF, Bobby. **Enterprise integration patterns**: designing, building, and deploying messaging solutions. Boston: Addison-Wesley, 2003.

MLFLOW. **ML model registry**. [*S. l.*], 2025a. Disponível em: https://mlflow.org/docs/latest/ml/model-registry/. Acesso em: 2 dez. 2026.

MLFLOW. **Model registry workflows**. [*S. l.*], 2025b. Disponível em: https://mlflow.org/docs/latest/ml/model-registry/workflow/. Acesso em: 2 dez. 2026.

MLFLOW. **Backend stores**. [*S. l.*], 2025c. Disponível em: https://mlflow.org/docs/latest/self-hosting/architecture/backend-store/. Acesso em: 2 dez. 2026.

MLFLOW. **ML dataset tracking**. [*S. l.*], 2025d. Disponível em: https://mlflow.org/docs/latest/ml/dataset/. Acesso em: 2 dez. 2026.

RICHARDSON, Chris. **Microservices patterns**: with examples in Java. Shelter Island: Manning, 2018.

SADALAGE, Pramod J.; FOWLER, Martin. **NoSQL distilled**: a brief guide to the emerging world of polyglot persistence. Upper Saddle River: Addison-Wesley, 2012.

SCHELTER, Sebastian et al. On challenges in machine learning model management. **IEEE Data Engineering Bulletin**, v. 41, n. 4, p. 5-15, dez. 2018.

VARTAK, Manasi et al. ModelDB: a system for machine learning model management. In: WORKSHOP ON HUMAN-IN-THE-LOOP DATA ANALYTICS, 2016, San Francisco. **Proceedings** [...]. New York: ACM, 2016. DOI: 10.1145/2939502.2939516.

ZAHARIA, Matei et al. Accelerating the machine learning lifecycle with MLflow. **IEEE Data Engineering Bulletin**, v. 41, n. 4, p. 39-45, dez. 2018.
