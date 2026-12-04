# 4. Modelagem

> Rascunho da seção 4. Os diagramas UML (componentes, classes e sequência) são escritos em PlantUML: os fontes ficam em `docs/diagramas/*.puml` e as imagens `.svg` são geradas a partir deles com `plantuml -tsvg docs/diagramas/*.puml`. Os diagramas simples (modelo relacional e ciclo de estágio) ficam em Mermaid, que o GitHub renderiza direto no Markdown. As descrições serão completadas junto com a implementação.

## 4.1 Diagrama de componentes

O sistema tem quatro módulos Java e um script de apoio em Python. O módulo `comum` guarda o que os outros três compartilham: o enum de estágios com a regra de transição e o evento canônico.

![Diagrama de componentes](diagramas/componentes.svg)

Fonte: [diagramas/componentes.puml](diagramas/componentes.puml)

## 4.2 Modelo relacional (desktop, SQLite)

O esquema é criado por um `schema.sql` escrito à mão, e o Hibernate apenas o valida (`hbm2ddl.auto=validate`). O motivo é que o SQLite não altera tabelas para acrescentar restrições, e o Hibernate cria chaves estrangeiras com `ALTER TABLE`. No `schema.sql`, as chaves estrangeiras ficam declaradas na própria tabela, com `ON DELETE CASCADE`, exceto `execucao_dataset.dataset_id`, que usa `ON DELETE RESTRICT`: um dataset usado por alguma execução não pode ser apagado. As chaves primárias usam `INTEGER PRIMARY KEY AUTOINCREMENT`, para que um identificador apagado nunca seja reaproveitado; nas entidades, os ids são `Long` mapeados como `INTEGER` com `@JdbcTypeCode`, porque é esse o tipo que o Hibernate encontra ao validar o esquema. O SQLite só aplica chaves estrangeiras com `foreign_keys` ligado na conexão, o que é configurado na URL JDBC. Restrições compostas: `experimento (projeto_id, nome)`, `parametro (execucao_id, chave)` e `metrica (execucao_id, chave)` são únicas.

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
        INTEGER projeto_id FK
        TEXT nome
        TEXT descricao
    }
    execucao {
        INTEGER id PK
        INTEGER experimento_id FK
        TEXT algoritmo
        TEXT status
        TEXT inicio "ISO-8601"
        TEXT fim "ISO-8601"
        TEXT artefato_uri
    }
    parametro {
        INTEGER id PK
        INTEGER execucao_id FK
        TEXT chave
        TEXT valor
    }
    metrica {
        INTEGER id PK
        INTEGER execucao_id FK
        TEXT chave
        REAL valor
    }
    dataset {
        INTEGER id PK
        TEXT nome
        TEXT versao
        TEXT caminho
        INTEGER num_linhas
        TEXT hash_sha256 UK
    }
    execucao_dataset {
        INTEGER id PK
        INTEGER execucao_id FK
        INTEGER dataset_id FK
        TEXT papel "TREINO, VALIDACAO ou TESTE"
    }
    promocao {
        INTEGER id PK
        INTEGER execucao_id FK, UK
        TEXT evento_id UK
        TEXT evento_json "evento completo, para reenvio"
        TEXT status "PENDENTE ou ENVIADO"
        TEXT versao_id_catalogo "preenchido na volta (final)"
        TEXT estagio_catalogo "preenchido na volta (final)"
        TEXT criada_em "ISO-8601"
    }
```

- `instalacao` tem uma única linha, criada na primeira execução do desktop. O UUID dela distingue as execuções de desktops diferentes, já que o número da execução só é único dentro de cada arquivo SQLite.
- O *hash* SHA-256 de cada dataset é calculado pelo próprio desktop, com `MessageDigest`, ao cadastrar o arquivo. O manifesto do gerador informa só o número de linhas.

As mesmas tabelas, vistas como entidades JPA:

![Entidades JPA do desktop](diagramas/classes-desktop.svg)

Fonte: [diagramas/classes-desktop.puml](diagramas/classes-desktop.puml)

A tabela `promocao` guarda o evento completo antes da publicação no Redis. A promoção só passa para `ENVIADO` quando o `PUBLISH` informa que ao menos um assinante recebeu a mensagem. Se o integrador estiver fora do ar, a promoção fica `PENDENTE`, e a entrega final reenvia o mesmo evento, com o mesmo `eventoId`. Isso contorna o fato de o Redis Pub/Sub não guardar mensagens.

## 4.3 Modelo de documentos (catálogo, MongoDB)

São três coleções. As versões ficam numa coleção própria, e não dentro do modelo, porque crescem sem limite e são consultadas por estágio entre modelos diferentes. Métricas, parâmetros e referências a datasets ficam embutidos no documento da versão, que é lido e gravado de uma vez só. A cópia de cada referência a dataset é imutável: se o dataset ganhar uma versão nova, a versão do modelo continua apontando para os dados com que foi treinada.

![Modelo de documentos do catálogo](diagramas/classes-catalogo.svg)

Fonte: [diagramas/classes-catalogo.puml](diagramas/classes-catalogo.puml)

Índices únicos: `modelos.nome`, `versoes (modeloId, numero)`, `versoes (origem.instalacaoId, origem.execucaoId)`, `datasets (nome, versao)` e `datasets.hashSha256`. O índice da origem é parcial (só vale para documentos que têm origem), porque uma versão cadastrada direto pela API não tem execução de origem. O Spring Data MongoDB não cria índices sozinho por padrão, então a API os cria na inicialização, com `IndexOperations`.

O número da versão é gerado pela API, incrementando `modelos.ultimaVersao` de forma atômica. Antes de incrementar, a API verifica se a origem já está registrada e, nesse caso, responde 409 sem gastar um número.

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
- Os dados de cada dataset bastam para o integrador encontrá-lo no catálogo pelo *hash* ou cadastrá-lo, se ainda não existir.

## 4.5 Ciclo de estágio de uma versão

A regra fica no enum `Estagio` do módulo `comum`, usada pela API. Qualquer transição fora do diagrama devolve HTTP 422.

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

Na entrega parcial, o fluxo vai até o integrador validar o evento e registrá-lo no log. Os passos seguintes (datasets, modelo, versão, retorno ao desktop e fila de erros) entram na entrega final.

![Sequência da promoção de uma execução](diagramas/sequencia-promocao.svg)

Fonte: [diagramas/sequencia-promocao.puml](diagramas/sequencia-promocao.puml)

## 4.7 Endpoints da API

| Método | Caminho | Uso | Respostas de erro |
|---|---|---|---|
| GET | `/modelos?nome=` | Lista modelos, com filtro opcional por nome | — |
| POST | `/modelos` | Cria um modelo | 400, 409 (nome repetido) |
| GET, PUT, DELETE | `/modelos/{id}` | Consulta, altera ou remove um modelo | 400, 404 |
| GET | `/modelos/{id}/versoes?estagio=` | Lista as versões de um modelo, com filtro opcional por estágio | 404 |
| POST | `/modelos/{id}/versoes` | Cria uma versão em NENHUM; aceita a origem opcional | 400, 404, 409 (origem já registrada) |
| GET | `/versoes/{id}` | Consulta uma versão | 404 |
| PATCH | `/versoes/{id}/estagio` | Muda o estágio de uma versão | 400, 404, 422 (transição inválida) |
| GET | `/datasets?hashSha256=` | Lista datasets, com filtro opcional por *hash* | — |
| POST | `/datasets` | Cadastra um dataset | 400, 409 (nome e versão ou *hash* repetidos) |
