# 5. Documentação do código e da API

A documentação do projeto tem quatro partes:
- o README, que diz como rodar cada parte;
- o JavaDoc das classes;
- a especificação OpenAPI da API, com o Swagger UI;
- os diagramas da seção 4.

Tudo fica no repositório e muda no mesmo pull request que muda o código. A integração contínua (seção 5.5) confere a cada pull request que o código compila, que os testes passam e que o `openapi.yaml` continua igual ao que a API gera.

## 5.1 README

O [README](../README.md) resume o projeto, lista os requisitos (Java 21, Maven 3.9 ou superior, Docker e, para o gerador, o `uv`), traz os comandos para rodar cada parte e aponta para as seções deste documento. Os comandos, a partir da raiz do repositório:

| Para | Comando |
|---|---|
| Subir o MongoDB e o Redis | `docker compose up -d` |
| Compilar, rodar os testes e medir a cobertura | `mvn verify` |
| Instalar os módulos no repositório Maven local (necessário antes de rodar um módulo sozinho) | `mvn install -DskipTests` |
| Abrir o desktop | `mvn -pl desktop javafx:run` |
| Subir a API | `mvn -pl api spring-boot:run` |
| Subir o integrador | `mvn -pl integrador exec:java` |
| Passar de novo pela rota os eventos da fila de erros | `mvn -pl integrador exec:java -Dexec.args=reprocessar` |
| Gerar os dados de exemplo em `gerador/data` | `cd gerador && uv run gerador` |
| Rodar os testes do gerador | `cd gerador && uv run pytest` |

O integrador fica no terminal até ser encerrado com Ctrl+C. Ele registra no log cada evento recebido e o que fez com ele: os datasets e o modelo cadastrados, a versão registrada, o retorno publicado, cada nova tentativa e a ida para a fila de erros. Com o argumento `reprocessar`, ele passa pela rota os eventos da fila de erros, informa quantos restam e termina.

A API também pode ser subida pelo jar executável, depois de `mvn install -DskipTests`: `java -jar api/target/api-0.1.0-SNAPSHOT-exec.jar`. O jar executável leva o classificador `exec`, porque o jar comum do módulo serve de dependência ao módulo `e2e`.

O gerador aceita as opções abaixo, todas com valor padrão. Com os mesmos valores, gera os mesmos arquivos, com o mesmo *hash*:

| Opção | Padrão | Uso |
|---|---|---|
| `--saida` | `data` | Pasta dos arquivos e do manifesto |
| `--semente` | `42` | Semente dos números aleatórios e do Faker |
| `--versao` | `1.0` | Versão dos datasets, que vai no nome dos arquivos e no manifesto |
| `--clientes`, `--produtos`, `--pedidos` | `10000`, `500`, `50000` | Quantidade de linhas de cada arquivo; os itens de pedido saem de 1 a 5 por pedido |

Os endereços têm valores padrão que apontam para o Docker Compose e podem ser trocados na linha de comando:

| Propriedade | Padrão | Usada por | Exemplo |
|---|---|---|---|
| `mlregistry.db` | `~/.mlregistry/mlregistry.db` | desktop | `mvn -pl desktop javafx:run -Dmlregistry.db=/tmp/teste.db` |
| `mlregistry.redis` | `redis://localhost:6379` | desktop e integrador | `mvn -pl integrador exec:java -Dmlregistry.redis=redis://outra-maquina:6379` |
| `mlregistry.api` | `http://localhost:8080` | desktop (sincronização ao abrir) e integrador | `mvn -pl desktop javafx:run -Dmlregistry.api=http://outra-maquina:8080` |
| `spring.mongodb.uri` | `mongodb://localhost:27017/mlregistry` | api | variável de ambiente `SPRING_MONGODB_URI` |

## 5.2 JavaDoc

Todos os tipos do código de produção têm comentário JavaDoc. São 105 classes, *records*, enums e interfaces: 7 no `comum`, 30 na `api`, 53 no `desktop` e 15 no `integrador`. O comentário diz para que serve o tipo e, quando há, a decisão por trás dele. Alguns exemplos:
- o de `TratamentoDeErros` diz que as exceções viram respostas `application/problem+json` (RFC 9457);
- o de `ViolacaoDeRestricao` diz quais mensagens do SQLite ele procura para reconhecer a restrição violada;
- o de `RotaDePromocao` descreve os passos da rota, por que podem ser repetidos e o que acontece em cada tipo de falha.

No gerador, cada arquivo Python começa com uma *docstring* que diz o que ele faz.

Para gerar o HTML, depois de `mvn install -DskipTests`:

```bash
mvn javadoc:javadoc
```

Cada módulo ganha a sua página em `<módulo>/target/reports/apidocs/index.html`. O HTML não vai para o repositório, porque é gerado a partir do código.

## 5.3 API: OpenAPI e Swagger UI

A API usa o Springdoc OpenAPI, que gera a especificação a partir dos controladores. Cada controlador tem `@Tag` (Modelos, Versões e Datasets), cada endpoint tem `@Operation` com um resumo, e os endpoints que podem falhar listam cada código de resposta com `@ApiResponse`, inclusive os de erro da tabela da seção 4.7. Com a API no ar:

| Endereço | Conteúdo |
|---|---|
| <http://localhost:8080/swagger-ui.html> | Swagger UI, para consultar e chamar os endpoints pelo navegador |
| <http://localhost:8080/v3/api-docs> | Especificação OpenAPI 3.1 em JSON |
| <http://localhost:8080/v3/api-docs.yaml> | A mesma especificação em YAML |

A especificação lista as 12 operações da seção 4.7, com o resumo e as respostas de cada uma.
- **Erros:** as respostas de erro vêm documentadas como `application/problem+json`, com o esquema `Problema` (`type`, `title`, `status`, `detail`, `instance` e `campos`). As de sucesso vêm como `application/json`.
- **Servidor:** `http://localhost:8080`, para que o **Try it out** do Swagger UI funcione sem ajuste.

A cópia exportada fica em [`docs/openapi.yaml`](openapi.yaml), com as chaves em ordem alfabética, para que o diff de um pull request mostre só o que mudou. A seção 3.5 previa exportar com `curl`, porque o plugin Maven do Springdoc exige a API no ar durante o build. A exportação acabou ficando num teste:
- o `OpenApiTest` sobe a API num contexto de teste, pede `/v3/api-docs.yaml` e compara a resposta com o arquivo;
- se um controlador mudar e o arquivo não, o teste falha, e o CI também.

Para atualizar o arquivo depois de mudar a API:

```bash
mvn -pl api test -Dtest=OpenApiTest -Dopenapi.atualizar=true
```

## 5.4 Diagramas

Os diagramas UML ficam em `docs/diagramas/*.puml` e são desenhados com o PlantUML 1.2026.10 (seção 2.5.7). Para gerar as imagens:

```bash
plantuml -tsvg docs/diagramas/*.puml
```

O comando grava cada `.svg` ao lado do fonte, e os dois vão juntos no commit. Os diagramas de componentes e de classes usam o layout `smetana`, que vem dentro do PlantUML, então não é preciso instalar o Graphviz. O modelo relacional (seção 4.2) e o ciclo de estágio (seção 4.5) são escritos em Mermaid, dentro do próprio Markdown.

## 5.5 Integração contínua e cobertura

O workflow [`.github/workflows/ci.yml`](../.github/workflows/ci.yml) roda a cada pull request e a cada push na `main`, com dois jobs:

| Job | O que faz |
|---|---|
| Java 21 (Maven) | Roda `mvn -B -ntp verify` no Ubuntu, com o MongoDB 8.0 como serviço do job, no lugar do Docker Compose. O Redis dos testes e o MongoDB do `e2e` sobem com o Testcontainers, no Docker do próprio runner. Os relatórios de teste e de cobertura ficam guardados no artefato `relatorios`, mesmo quando um teste falha. |
| Gerador (Python 3.11) | Roda `uv run --locked pytest -q` na pasta `gerador`, com as versões travadas no `uv.lock`. |

O workflow só lê o repositório (`permissions: contents: read`). Um push novo na mesma branch cancela a execução anterior.

O JaCoCo roda em todos os módulos Java, dentro do `mvn verify`:
- **Por módulo:** cada um grava o seu relatório em `<módulo>/target/site/jacoco/index.html`, só com os testes do próprio módulo.
- **Agregado:** o módulo `e2e` grava em `e2e/target/site/jacoco-aggregate/index.html` um relatório que soma os testes de todos os módulos e os testes ponta a ponta.

Os números estão na seção 6.3.
