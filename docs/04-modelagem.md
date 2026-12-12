# 4. Modelagem

> Os diagramas UML (componentes, classes e sequência) são escritos em PlantUML: os fontes ficam em `docs/diagramas/*.puml`, e as imagens `.svg` são geradas a partir deles (seção 5.4). O modelo relacional e o ciclo de estágio ficam em Mermaid, que o GitHub renderiza direto no Markdown. A seção descreve o que está implementado na entrega final. Quando ajuda a ligar o texto ao histórico do repositório, a tarefa da seção 3.4 que trouxe cada parte aparece entre parênteses, como (F1).

## 4.1 Diagrama de componentes

O sistema tem quatro módulos Java num projeto Maven multi-módulo, um quinto módulo só de testes e um gerador de dados em Python.

- **`comum`**: o que os outros três compartilham:
  - o enum `Estagio`, com a regra de transição;
  - o evento canônico `EventoVersaoPromovida`, com os enums `TarefaML` e `PapelDataset`;
  - o evento de retorno `EventoVersaoRegistrada`;
  - os nomes dos canais no Redis, na constante `CANAL` de cada evento;
  - a conversão dos dois eventos de e para JSON (`EventosJson`).
- **`desktop`**: aplicativo JavaFX que guarda o histórico de experimentos de um cientista de dados num arquivo SQLite, por JPA com Hibernate. É também quem publica o evento de promoção no Redis, com o Lettuce. Ao abrir, assina o canal de retorno, sincroniza as promoções pela API e reenvia as que ficaram pendentes.
- **`api`**: API REST em Spring Boot que mantém o catálogo compartilhado de modelos, versões e datasets no MongoDB, com Spring Data MongoDB.
- **`integrador`**: assina o canal `mlregistry.eventos` com o Lettuce e entrega cada mensagem a uma rota Apache Camel. A rota registra a versão no catálogo pela API, devolve o resultado ao desktop pelo canal `mlregistry.retorno` e guarda na lista `mlregistry.dlq` os eventos que não conseguiu registrar (seção 4.6).
- **`e2e`**: só testes. Sobe a API, o integrador e o desktop sem a tela no mesmo processo, com o Redis e o MongoDB em Testcontainers (seção 6.2).
- **`gerador`**: projeto Python 3.11, rodado com o `uv`, que gera os arquivos Parquet de exemplo e o manifesto (seção 4.8).

O MongoDB e o Redis rodam no Docker Compose, com as portas presas ao `localhost`. O módulo `e2e` não aparece no diagrama, porque não faz parte do sistema em funcionamento.

![Diagrama de componentes](diagramas/componentes.svg)

Fonte: [diagramas/componentes.puml](diagramas/componentes.puml)

## 4.2 Modelo relacional (desktop, SQLite)

O esquema é criado por um `schema.sql` escrito à mão, que a classe `BancoSqlite` aplica ao abrir o banco, e o Hibernate apenas o valida (`hbm2ddl.auto=validate`). O motivo é que o SQLite não altera tabelas para acrescentar restrições, e o Hibernate cria chaves estrangeiras com `ALTER TABLE`. Por isso, no `schema.sql`, as chaves estrangeiras ficam declaradas na própria tabela.

Quase todas as chaves estrangeiras usam `ON DELETE CASCADE`: apagar um projeto apaga seus experimentos, e apagar uma execução apaga seus parâmetros, métricas e vínculos com datasets. Duas usam `ON DELETE RESTRICT`:

- **`execucao_dataset.dataset_id`**: um dataset usado por alguma execução não pode ser apagado, para que a execução não perca a referência aos dados com que foi treinada.
- **`promocao.execucao_id`**: uma execução promovida não pode ser apagada, nem pela cascata do experimento ou do projeto. Ela é a origem de uma versão no catálogo, e o evento guardado em `promocao` serve para o reenvio.

As chaves primárias usam `INTEGER PRIMARY KEY AUTOINCREMENT`, para que um identificador apagado nunca seja reaproveitado. Nas entidades, os ids numéricos são `Long` mapeados como `INTEGER` com `@JdbcTypeCode`, porque é esse o tipo que o Hibernate encontra ao validar o esquema. Já `dataset.num_linhas` é `BIGINT`: no SQLite as duas têm a mesma afinidade (inteiro de 64 bits), mas o Hibernate só valida um `Long` contra `BIGINT`, e o `@JdbcTypeCode(INTEGER)` truncaria contagens acima de 2³¹. As datas são gravadas como texto ISO-8601, por um conversor JPA.

O SQLite só aplica chaves estrangeiras com `foreign_keys` ligado em cada conexão, o que é feito na URL JDBC (`?foreign_keys=on`).

Restrições de unicidade: `projeto.nome`, `experimento (projeto_id, nome)`, `parametro (execucao_id, chave)`, `metrica (execucao_id, chave)`, `dataset (nome, versao)`, `dataset.hash_sha256`, `execucao_dataset (execucao_id, dataset_id, papel)`, `promocao.execucao_id` e `promocao.evento_id`. As colunas `execucao_dataset.papel` e `promocao.status` têm `CHECK` com os valores permitidos.

```mermaid
erDiagram
    projeto ||--o{ experimento : possui
    experimento ||--o{ execucao : possui
    execucao ||--o{ parametro : tem
    execucao ||--o{ metrica : tem
    execucao ||--o{ execucao_dataset : usa
    dataset ||--o{ execucao_dataset : "usado em"
    execucao ||--o| promocao : "promovida em"

    instalacao {
        TEXT id PK "UUID gerado na primeira execução"
        TEXT criada_em "ISO-8601"
    }
    projeto {
        INTEGER id PK
        TEXT nome UK
        TEXT descricao
        TEXT criado_em "ISO-8601"
    }
    experimento {
        INTEGER id PK
        INTEGER projeto_id FK "CASCADE"
        TEXT nome "único no projeto"
        TEXT descricao
    }
    execucao {
        INTEGER id PK
        INTEGER experimento_id FK "CASCADE"
        TEXT algoritmo
        TEXT status
        TEXT inicio "ISO-8601"
        TEXT fim "ISO-8601"
        TEXT artefato_uri
    }
    parametro {
        INTEGER id PK
        INTEGER execucao_id FK "CASCADE"
        TEXT chave "única na execução"
        TEXT valor
    }
    metrica {
        INTEGER id PK
        INTEGER execucao_id FK "CASCADE"
        TEXT chave "única na execução"
        REAL valor
    }
    dataset {
        INTEGER id PK
        TEXT nome "único junto com versao"
        TEXT versao
        TEXT caminho
        BIGINT num_linhas "opcional"
        TEXT hash_sha256 UK
    }
    execucao_dataset {
        INTEGER id PK
        INTEGER execucao_id FK "CASCADE"
        INTEGER dataset_id FK "RESTRICT"
        TEXT papel "TREINO, VALIDACAO ou TESTE"
    }
    promocao {
        INTEGER id PK
        INTEGER execucao_id FK, UK "RESTRICT"
        TEXT evento_id UK
        TEXT evento_json "evento completo, para reenvio"
        TEXT status "PENDENTE ou ENVIADO"
        TEXT versao_id_catalogo "preenchido pelo retorno"
        TEXT estagio_catalogo "preenchido pelo retorno"
        TEXT criada_em "ISO-8601"
    }
```

- `instalacao` tem uma única linha, criada na primeira execução do desktop. O UUID dela distingue as execuções de desktops diferentes, já que o número da execução só é único dentro de cada arquivo SQLite.
- O *hash* SHA-256 de cada dataset é calculado pelo próprio desktop, com `MessageDigest`, quando o usuário escolhe o arquivo, numa thread à parte para não travar a tela. O número de linhas é opcional no cadastro. O manifesto do gerador traz esse número e o *hash* de cada arquivo, para conferência.
- Como o esquema usa `CREATE TABLE IF NOT EXISTS`, uma restrição nova só vale para bancos criados depois dela. O projeto não usa ferramenta de migração: durante o desenvolvimento, basta apagar `~/.mlregistry/mlregistry.db`.

As mesmas tabelas, vistas como entidades JPA:

![Entidades JPA do desktop](diagramas/classes-desktop.svg)

Fonte: [diagramas/classes-desktop.puml](diagramas/classes-desktop.puml)

As associações são mapeadas num sentido só, do lado da tabela que tem a chave estrangeira (`@ManyToOne`, e `@OneToOne` em `Promocao`). As listas no sentido contrário, como as execuções de um experimento, são consultas dos repositórios, e não coleções nas entidades.

O acesso ao banco fica no pacote `repositorio`. Um `Repositorio<T, ID>` genérico faz a busca, a listagem, a gravação e a remoção, cada uma na sua transação, e traduz as violações de restrição do SQLite (`UNIQUE constraint failed` e `FOREIGN KEY constraint failed`) em exceções com mensagens para a tela, como registro repetido, referência inexistente e registro em uso. Os repositórios de cada tabela acrescentam as consultas e regras próprias, como a remoção recusada de uma execução promovida.

A tabela `promocao` é a caixa de saída do desktop. Ao promover uma execução, o desktop monta o evento com os dados gravados dela e o guarda como `PENDENTE`, com o JSON completo, numa transação só. Depois publica esse JSON no Redis. A promoção só passa para `ENVIADO` quando o `PUBLISH` informa que ao menos um assinante recebeu a mensagem. Se nenhum integrador estiver ouvindo, ou se o Redis não responder, ela fica `PENDENTE`. O desktop reenvia as pendentes ao abrir e pelo botão **Reenviar pendentes**, da mais antiga para a mais nova, com o JSON guardado e, portanto, com o mesmo `eventoId` (F4). Isso contorna o fato de o Redis Pub/Sub não guardar mensagens.

As colunas `versao_id_catalogo` e `estagio_catalogo` guardam a versão que a execução virou no catálogo e o estágio atual dela (F5). Elas são preenchidas pelo retorno do integrador ou pela sincronização ao abrir, descritos nas seções 4.4 e 4.6. A promoção também recusa uma execução sem artefato, porque a API exige o `artefatoUri` da versão: sem essa conferência, o desktop aceitaria uma promoção que o catálogo recusaria.

## 4.3 Modelo de documentos (catálogo, MongoDB)

São três coleções. As versões ficam numa coleção própria, e não dentro do modelo, porque crescem sem limite e são consultadas por estágio entre modelos diferentes. Métricas, parâmetros e referências a datasets ficam embutidos no documento da versão, que é lido e gravado de uma vez só. A cópia de cada referência a dataset é imutável: se o dataset ganhar uma versão nova, a versão do modelo continua apontando para os dados com que foi treinada.

![Modelo de documentos do catálogo](diagramas/classes-catalogo.svg)

Fonte: [diagramas/classes-catalogo.puml](diagramas/classes-catalogo.puml)

Índices únicos: `modelos.nome`, `versoes (modeloId, numero)`, `versoes (origem.instalacaoId, origem.execucaoId)`, `datasets (nome, versao)` e `datasets.hashSha256`. O índice da origem é parcial (só vale para documentos que têm origem), porque uma versão cadastrada direto pela API não tem execução de origem. O Spring Data MongoDB não cria índices sozinho por padrão, então a API os cria na inicialização, com `IndexOperations`.

O número da versão é gerado pela API, incrementando `modelos.ultimaVersao` de forma atômica (`findAndModify` com `$inc`). Antes de incrementar, a API verifica se a origem já está registrada e se todos os datasets informados existem. Se a origem já existe, responde 409; se falta um dataset, 404. Nos dois casos, nenhum número é gasto.

- **Datasets da versão:** na criação, cada dataset é informado pelo *hash* e pelo papel. A API encontra o dataset no catálogo e embute uma cópia (`DatasetRef`) na versão.
- **Alteração simultânea:** cada versão tem o campo `revisao`, com `@Version` do Spring Data. Se duas requisições mudarem o estágio da mesma versão ao mesmo tempo, a segunda recebe 409, em vez de sobrescrever a primeira.
- **Remoção:** remover um modelo remove também as versões dele. O modelo sai primeiro, para que uma versão criada no mesmo instante não consiga mais número.
- **Chaves com ponto:** chaves como `learning.rate` em `parametros` e `metricasResumo` são gravadas como vieram. O MongoDB aceita pontos em nomes de campo desde a versão 5.0, mas o Spring Data recusa a gravação por padrão; a API liga a opção que preserva as chaves.

## 4.4 Modelo canônico do evento

O desktop publica um evento por promoção no canal `mlregistry.eventos`. O formato não depende do SQLite nem do MongoDB.

```json
{
  "eventoId": "3f1c2a9e-7b4d-4c1e-9a52-0d6e8f3b2c71",
  "tipo": "VersaoPromovida",
  "versaoEsquema": 1,
  "ocorridoEm": "2026-12-05T14:03:22Z",
  "origem": "desktop",
  "dados": {
    "instalacaoId": "b51f0c7e-2d8a-4f3b-9c61-7a2e4d9f0b13",
    "execucaoId": 42,
    "projeto": "churn",
    "experimento": "baseline-xgboost",
    "modeloNome": "churn-classifier",
    "tarefa": "CLASSIFICACAO",
    "artefatoUri": "artefatos/churn-classifier/execucao-42.joblib",
    "parametros": { "max_depth": "6", "learning_rate": "0.1" },
    "metricas": { "auc": 0.91, "f1": 0.84 },
    "datasets": [
      {
        "nome": "clientes",
        "versao": "2.1",
        "caminho": "data/clientes_v2_1.parquet",
        "numLinhas": 10000,
        "hashSha256": "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08",
        "papel": "TREINO"
      }
    ]
  }
}
```

- `(instalacaoId, execucaoId)` é a chave natural: a mesma execução nunca gera duas versões, mesmo que o evento seja reenviado.
- `eventoId` identifica o evento e se repete no reenvio, porque o desktop reenvia o JSON guardado em `promocao`.
- `versaoEsquema` permite evoluir o formato sem quebrar o integrador.
- `modeloNome` e `tarefa` não ficam gravados na execução: o usuário os informa na janela de promoção.
- Os dados de cada dataset bastam para o integrador encontrá-lo no catálogo pelo *hash* ou cadastrá-lo, se ainda não existir. `numLinhas` pode ser `null`, porque o número de linhas é opcional no cadastro do desktop. A API também aceita o campo vazio em `POST /datasets` (F1). A alternativa, torná-lo obrigatório no desktop, recusaria datasets que o usuário não contou.

O evento é um `record` do módulo `comum`, e a conversão de e para JSON fica em `EventosJson`, com Jackson e datas em ISO-8601. Campos desconhecidos são ignorados, para que um evento com campos novos não quebre um integrador antigo. Um JSON inválido, ou o literal `null`, vira `EventoInvalidoException`.

O integrador confere o `tipo` e a `versaoEsquema` de cada mensagem. Tipo desconhecido, versão de esquema diferente de 1 ou JSON inválido viram um aviso no log, e a mensagem para ali: não chega à API nem à fila de erros, porque reprocessá-la daria o mesmo resultado. Um evento válido é registrado no log com o `eventoId`, a execução, a instalação, o modelo e a contagem de parâmetros, métricas e datasets, e segue pela rota.

### Evento de retorno

Depois de registrar a versão, o integrador publica um evento no canal `mlregistry.retorno`, no sentido contrário (F5):

```json
{
  "tipo": "VersaoRegistrada",
  "versaoEsquema": 1,
  "ocorridoEm": "2026-12-05T14:03:23Z",
  "eventoIdDaPromocao": "3f1c2a9e-7b4d-4c1e-9a52-0d6e8f3b2c71",
  "instalacaoId": "b51f0c7e-2d8a-4f3b-9c61-7a2e4d9f0b13",
  "execucaoId": 42,
  "modeloId": "6b1c9b05aef8e1011da1bc41",
  "modeloNome": "churn-classifier",
  "versaoId": "6b1c9b05aef8e1011da1bc42",
  "numero": 3,
  "estagio": "NENHUM"
}
```

- **Evento repetido:** o retorno também é publicado, com a versão que já existia.
- **Quem aplica o retorno:** todos os desktops assinam o mesmo canal. Cada um só aplica o retorno da própria instalação e, dentro dela, só o que traz o `eventoIdDaPromocao` gravado na promoção daquela execução. Os outros são ignorados.
- **Aplicar de novo:** aplicar o mesmo retorno duas vezes não muda nada.
- **Desktop fechado:** como o Pub/Sub não guarda mensagens, um retorno publicado com o desktop fechado se perde. Por isso o desktop também consulta `GET /versoes?instalacaoId=` ao abrir. A mesma consulta traz o estágio que mudou no catálogo depois do retorno.

## 4.5 Ciclo de estágio de uma versão

A regra fica no enum `Estagio` do módulo `comum`, no método `podeIrPara`, e é usada pela API. Qualquer transição fora do diagrama devolve HTTP 422, com os destinos permitidos a partir do estágio atual na mensagem.

```mermaid
stateDiagram-v2
    [*] --> NENHUM : versão criada
    NENHUM --> STAGING : promover para validação
    NENHUM --> ARCHIVED : descartar
    STAGING --> PRODUCTION : aprovar
    STAGING --> ARCHIVED : reprovar
    PRODUCTION --> ARCHIVED : substituir ou retirar
    ARCHIVED --> [*]
```

## 4.6 Sequência: promoção de uma execução

O desktop publica o evento, e o integrador o recebe numa fila em memória do Camel (`seda:eventos`), que separa a thread do Lettuce do processamento. A rota tem quatro passos:

1. confere o evento;
2. garante cada dataset pelo *hash*;
3. garante o modelo pelo nome;
4. cria a versão com a origem.

**Idempotência.** Todos os passos podem ser repetidos sem efeito duplicado: os dois do meio consultam antes de cadastrar, e a origem `(instalacaoId, execucaoId)` é única no catálogo. Um evento que chega de novo recebe 409 na criação da versão. O integrador trata esse 409 como evento já processado, busca a versão existente em `GET /versoes` e segue para o retorno (F2).

**Falhas** (F3):
- **Falha passageira:** API fora do ar, sem resposta em 5 s (2 s para conectar) ou respondendo 5xx. O passo que falhou é repetido até 3 vezes, com esperas de 1, 2 e 4 s.
- **Para a fila de erros:** se o passo ainda falhar, ou se a API responder 4xx, o evento vai para a lista `mlregistry.dlq` do Redis, com:
  - a mensagem original;
  - o `eventoId`;
  - o erro;
  - o número de tentativas;
  - o instante da falha.
- **Reprocessamento:** `mvn -pl integrador exec:java -Dexec.args=reprocessar` passa de novo pela rota cada evento da fila, do mais antigo para o mais novo, e termina. Um evento que falha de novo volta para a fila, depois de uma tentativa só.
- **Falha no retorno:** uma falha ao publicar o retorno só vai para o log. A versão já está no catálogo, e o desktop a encontra ao abrir.

**Do lado do desktop**, o usuário escolhe a execução na aba de execuções e clica em **Promover…**. Uma janela pede o nome do modelo e a tarefa. A publicação roda numa thread à parte, com esperas curtas (2 s para conectar e 3 s por comando), para que um Redis travado não congele a tela.

O resultado aparece na coluna **Promoção** da tabela:
- **Pendente**: nenhum integrador recebeu o evento.
- **Enviada**: algum integrador recebeu, e o retorno ainda não chegou.
- **No catálogo**: o retorno chegou, e a coluna mostra o estágio, como "No catálogo (sem estágio)" ou "No catálogo (Production)".

A faixa final do diagrama é o que o desktop faz ao abrir e no botão **Reenviar pendentes**: primeiro sincroniza as promoções com o catálogo, depois reenvia as pendentes.

![Sequência da promoção de uma execução](diagramas/sequencia-promocao.svg)

Fonte: [diagramas/sequencia-promocao.puml](diagramas/sequencia-promocao.puml)

## 4.7 Endpoints da API

A API atende em `http://localhost:8080`. As criações respondem 201, com o cabeçalho `Location` em modelos e versões, que têm consulta por id; a remoção responde 204. Os erros vêm em `application/problem+json` (RFC 9457). Nos erros de validação, a propriedade `campos` traz a mensagem de cada campo inválido. Um corpo que não é JSON válido também devolve 400.

| Método | Caminho | Uso | Respostas de erro |
|---|---|---|---|
| GET | `/modelos?nome=` | Lista modelos, com filtro opcional por nome | — |
| POST | `/modelos` | Cria um modelo | 400, 409 (nome repetido) |
| GET | `/modelos/{id}` | Consulta um modelo | 404 |
| PUT | `/modelos/{id}` | Altera nome, tarefa, descrição e projeto de um modelo | 400, 404, 409 (nome de outro modelo) |
| DELETE | `/modelos/{id}` | Remove um modelo e todas as suas versões | 404 |
| GET | `/modelos/{id}/versoes?estagio=` | Lista as versões de um modelo, em ordem de número, com filtro opcional por estágio | 400 (estágio desconhecido), 404 |
| POST | `/modelos/{id}/versoes` | Cria uma versão em NENHUM; aceita a origem opcional | 400, 404 (modelo ou dataset não cadastrado), 409 (origem já registrada) |
| GET | `/versoes?instalacaoId=&execucaoId=` | Busca as versões pela origem, em ordem de execução; `execucaoId` é opcional. O integrador usa a busca depois de um 409, e o desktop, ao abrir | 400 (`instalacaoId` ausente ou em branco, `execucaoId` não numérico) |
| GET | `/versoes/{id}` | Consulta uma versão | 404 |
| PATCH | `/versoes/{id}/estagio` | Muda o estágio de uma versão | 400, 404, 409 (alteração simultânea), 422 (transição inválida) |
| GET | `/datasets?hashSha256=` | Lista datasets, com filtro opcional por *hash* | — |
| POST | `/datasets` | Cadastra um dataset; `numLinhas` é opcional | 400, 409 (nome e versão ou *hash* repetidos) |

Num erro de validação, o integrador junta à mensagem do erro os campos da propriedade `campos`. Assim, a linha do log e a entrada da fila de erros mostram o motivo, e não só "Um ou mais campos estão inválidos.". A especificação OpenAPI, exportada em `docs/openapi.yaml`, e o Swagger UI estão descritos na seção 5.3.

## 4.8 Dados de exemplo (gerador)

O gerador cria dados sintéticos de e-commerce a partir de uma semente: a mesma semente gera os mesmos arquivos, com o mesmo *hash*. Os arquivos são Parquet com compressão Snappy e esquema fixo, com os tipos do PyArrow, para não depender da inferência do pandas. O nome de cada arquivo leva a versão, como `clientes_v1_0.parquet`.

| Arquivo | Colunas | Linhas no padrão |
|---|---|---|
| `clientes` | `cliente_id`, `nome`, `uf`, `segmento` (basico, padrao ou premium), `cadastrado_em` | 10.000 |
| `produtos` | `produto_id`, `nome`, `categoria`, `preco_base`, `custo` | 500 |
| `pedidos` | `pedido_id`, `cliente_id`, `data_pedido`, `status_pagamento` (concluido, pendente ou falhou), `total` | 50.000 |
| `itens_pedido` | `pedido_id`, `produto_id`, `quantidade`, `preco_unitario`, `total_item` | cerca de 150.000 (1 a 5 por pedido) |

Os dados têm as relações de um banco de pedidos:
- os pedidos apontam para clientes que existem;
- nenhum pedido é anterior ao cadastro do cliente;
- um pedido não repete produto;
- o total do pedido é a soma dos itens.

O manifesto (`manifesto.json`) lista os parâmetros usados e, para cada arquivo, o nome, a versão, o caminho, o número de linhas e o SHA-256. São os campos que o desktop pede no cadastro de um dataset.
