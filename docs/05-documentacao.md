# 5. Documentação do código e da API

A documentação do projeto tem quatro partes: o README, que diz como rodar cada parte; o JavaDoc das classes; a especificação OpenAPI da API, com o Swagger UI; e os diagramas da seção 4. Tudo fica no repositório e muda no mesmo pull request que muda o código.

## 5.1 README

O [README](../README.md) resume o projeto, lista os requisitos (Java 21, Maven 3.9 ou superior e Docker), traz os comandos para rodar cada parte e aponta para as seções deste documento. Os comandos, a partir da raiz do repositório:

| Para | Comando |
|---|---|
| Subir o MongoDB e o Redis | `docker compose up -d` |
| Compilar e rodar os testes | `mvn verify` |
| Instalar os módulos no repositório Maven local (necessário antes de rodar um módulo sozinho) | `mvn install -DskipTests` |
| Abrir o desktop | `mvn -pl desktop javafx:run` |
| Subir a API | `mvn -pl api spring-boot:run` |
| Subir o integrador | `mvn -pl integrador exec:java` |

O integrador fica no terminal, registrando no log cada evento recebido, até ser encerrado com Ctrl+C.

Os endereços têm valores padrão que apontam para o Docker Compose e podem ser trocados na linha de comando:

| Propriedade | Padrão | Usada por | Exemplo |
|---|---|---|---|
| `mlregistry.db` | `~/.mlregistry/mlregistry.db` | desktop | `mvn -pl desktop javafx:run -Dmlregistry.db=/tmp/teste.db` |
| `mlregistry.redis` | `redis://localhost:6379` | desktop e integrador | `mvn -pl integrador exec:java -Dmlregistry.redis=redis://outra-maquina:6379` |
| `spring.mongodb.uri` | `mongodb://localhost:27017/mlregistry` | api | variável de ambiente `SPRING_MONGODB_URI` |

## 5.2 JavaDoc

Todos os tipos do código de produção têm comentário JavaDoc: são 82 classes, *records*, enums e interfaces (6 no `comum`, 28 na `api`, 45 no `desktop` e 3 no `integrador`). O comentário diz para que serve o tipo e, quando há, a decisão por trás dele. Por exemplo, o de `TratamentoDeErros` diz que as exceções viram respostas `application/problem+json` (RFC 9457), e o de `ViolacaoDeRestricao` diz quais mensagens do SQLite ele procura para reconhecer a restrição violada.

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

A especificação lista as 11 operações da seção 4.7, com o resumo e as respostas de cada uma. Exportar o `openapi.yaml` para o repositório fica para a entrega final (F8). Como o plugin Maven do Springdoc exige a aplicação no ar durante o build, a seção 3.5 já prevê a exportação com `curl`, com a API no ar:

```bash
curl -o openapi.yaml http://localhost:8080/v3/api-docs.yaml
```

## 5.4 Diagramas

Os diagramas UML ficam em `docs/diagramas/*.puml` e são desenhados com o PlantUML 1.2026.10 (seção 2.5.7). Para gerar as imagens:

```bash
plantuml -tsvg docs/diagramas/*.puml
```

O comando grava cada `.svg` ao lado do fonte, e os dois vão juntos no commit. Os diagramas de componentes e de classes usam o layout `smetana`, que vem dentro do PlantUML, então não é preciso instalar o Graphviz. O modelo relacional (seção 4.2) e o ciclo de estágio (seção 4.5) são escritos em Mermaid, dentro do próprio Markdown.
