# 2. Objetivos

## 2.1 Objetivo geral

Construir o MLRegistry, um sistema que registra o ciclo de vida de modelos de aprendizado de máquina: o histórico de experimentos fica em um banco SQLite, no aplicativo desktop, e o catálogo compartilhado de modelos, versões e datasets fica em um banco MongoDB, atrás de uma API REST. Os dois bancos são sincronizados automaticamente por eventos.

## 2.2 Objetivos específicos

### Histórico de experimentos (desktop)

- **OE1.** Oferecer, em um aplicativo JavaFX organizado em MVC, o cadastro completo (criar, consultar, alterar e excluir) de projetos, experimentos e execuções de treino, com seus parâmetros, métricas e datasets, persistidos no SQLite via JPA.
- **OE2.** Permitir promover uma execução a versão de modelo, registrando a promoção no SQLite e publicando um evento.

### Catálogo (API)

- **OE3.** Expor uma API REST para modelos, versões e datasets, com persistência no MongoDB via Spring Data MongoDB.
- **OE4.** Validar as transições de estágio de cada versão (NENHUM → STAGING ou ARCHIVED; STAGING → PRODUCTION ou ARCHIVED; PRODUCTION → ARCHIVED), respondendo HTTP 422 a qualquer transição fora dessas.
- **OE5.** Documentar a API em OpenAPI, com Swagger UI gerado pelo Springdoc.

### Integração

- **OE6.** Definir um contrato de evento versionado, independente dos dois bancos (modelo canônico).
- **OE7.** Construir um integrador que consome os eventos do Redis Pub/Sub e registra as versões no catálogo pela API (garantindo antes os datasets e o modelo), de forma idempotente, com novas tentativas e fila de mensagens com erro.
- **OE8.** Reenviar as promoções que ficaram pendentes no SQLite, para contornar a perda de mensagens do Redis Pub/Sub.
- **OE9.** Devolver ao desktop o identificador e o estágio de cada versão registrada, para que os dois bancos guardem o vínculo entre a execução e a versão.

### Dados de exemplo

- **OE10.** Gerar datasets sintéticos de e-commerce em Parquet, com um manifesto que informa o número de linhas de cada arquivo; o *hash* SHA-256 é calculado pelo desktop ao cadastrar o arquivo.

### Qualidade e processo

- **OE11.** Validar o sistema com testes unitários e de integração, executados em integração contínua.
- **OE12.** Documentar o projeto (README, JavaDoc, OpenAPI e diagramas) e manter um fluxo rastreável: uma issue por tarefa, uma branch e um pull request por issue, commits pequenos e relatório individual.

## 2.3 Metas mensuráveis

| Meta | Critério de aceite | Entrega |
|---|---|---|
| Regras de estágio | As 16 combinações de estágio de origem e destino são testadas, e toda transição inválida devolve HTTP 422 | Parcial |
| Integridade relacional | Um teste que grava uma métrica de uma execução inexistente falha por violação de chave estrangeira | Parcial |
| Promoção sem integrador | Com o integrador fora do ar, a promoção fica `PENDENTE` | Parcial |
| Reenvio | Uma promoção `PENDENTE` é reenviada com o mesmo `eventoId` e vira versão no catálogo | Final |
| Sincronização | Uma execução promovida no desktop aparece como versão no catálogo, com a mesma instalação e o mesmo número de execução na origem, e o desktop recebe de volta o identificador da versão | Final |
| Idempotência | Reenviar um evento já processado não cria uma segunda versão (o catálogo responde 409 e o integrador ignora) | Final |
| Tratamento de falhas | Um evento que esgota 3 tentativas, ou que recebe 400 ou 422, vai para a fila `mlregistry.dlq` com o erro registrado | Final |
| Rastreabilidade dos dados | O *hash* SHA-256 calculado pelo desktop confere com o do arquivo Parquet e é o mesmo gravado no catálogo | Parcial (desktop) e final (catálogo) |

## 2.4 Escopo e entregas

**Dentro do escopo:** cadastro do histórico de experimentos (desktop), catálogo de modelos, versões e datasets (API), sincronização por eventos com idempotência, novas tentativas e fila de erros, retorno do identificador e do estágio da versão ao desktop, e geração de datasets de exemplo.

**Fora do escopo:** treinar modelos (o sistema registra treinos feitos fora dele), armazenar os arquivos binários dos modelos, autenticação e autorização, uso do desktop por vários usuários ao mesmo tempo, painéis analíticos e Redis Streams.

**Limitação conhecida:** o Redis Pub/Sub não guarda mensagens. Um evento publicado enquanto o integrador está fora do ar se perde. A tabela `promocao` do SQLite guarda o evento completo antes da publicação, a promoção só é marcada como enviada quando algum assinante recebeu a mensagem, e a entrega final reenvia as que ficaram pendentes.

### Entregas por etapa

| Etapa | Data | Escopo |
|---|---|---|
| **1. Parcial (70–80%)** | 05/12/2026 | Seções 1 a 6 da documentação; módulos `comum`, `api` e `desktop` com CRUD completo e testes; regra de estágio com HTTP 422; contrato do evento; publicação no Redis com registro da promoção; integrador que assina o canal e registra os eventos no log |
| **2. Final** | a definir | Integrador completo (chamada à API, idempotência, novas tentativas, fila de erros, reenvio de pendentes, retorno ao desktop); gerador de datasets em Parquet; testes ponta a ponta; integração contínua; `openapi.yaml` exportado; demonstração |
