# MLRegistry — grupo 7

Trabalho final de Software para Persistência de Dados (2026-2).

O MLRegistry registra o ciclo de vida de modelos de aprendizado de máquina. Um aplicativo desktop (JavaFX + SQLite) guarda o histórico de experimentos e execuções de treino de cada cientista de dados. Uma API (Spring Boot + MongoDB) mantém o catálogo compartilhado de modelos, versões e datasets, com o estágio de cada versão (NENHUM, STAGING, PRODUCTION, ARCHIVED). Um integrador, uma rota Apache Camel, leva as execuções promovidas do desktop para o catálogo pelo Redis Pub/Sub, sem criar versões repetidas, com novas tentativas e fila de erros, e devolve ao desktop a versão registrada. Um gerador em Python cria os dados sintéticos de e-commerce, em Apache Parquet, usados nos exemplos.

## Como rodar

Requisitos: Java 21, Maven 3.9 ou superior, Docker e, para o gerador, o [uv](https://docs.astral.sh/uv/).

```bash
docker compose up -d           # MongoDB e Redis, presos ao localhost
mvn verify                     # compila, roda os testes (os ponta a ponta precisam de Docker) e mede a cobertura
mvn install -DskipTests        # instala os módulos, para rodar cada um sozinho
mvn -pl desktop javafx:run     # abre o desktop
mvn -pl api spring-boot:run    # sobe a API em http://localhost:8080
mvn -pl integrador exec:java   # registra no catálogo cada promoção recebida
```

Para os dados de exemplo e a fila de erros:

```bash
cd gerador && uv run gerador  # grava os Parquet e o manifesto em gerador/data
mvn -pl integrador exec:java -Dexec.args=reprocessar   # passa de novo pela rota os eventos da fila de erros
```

O desktop grava em `~/.mlregistry/mlregistry.db`. Para usar outro arquivo: `mvn -pl desktop javafx:run -Dmlregistry.db=/caminho/arquivo.db`. O desktop e o integrador usam o Redis em `redis://localhost:6379` e a API em `http://localhost:8080`. Para outros endereços, acrescente `-Dmlregistry.redis=redis://host:porta` ou `-Dmlregistry.api=http://host:porta`. Com a API no ar, o Swagger UI fica em <http://localhost:8080/swagger-ui.html>, e a especificação exportada está em [docs/openapi.yaml](docs/openapi.yaml). Os detalhes estão na seção 5, e o roteiro da demonstração, na seção 7. O vídeo da demonstração está em [docs/video/demonstracao.mp4](docs/video/demonstracao.mp4).

## Documentação

| Seção | Arquivo |
|---|---|
| 1.1 Introdução | [docs/01-introducao.md](docs/01-introducao.md) |
| 1.2 Trabalhos relacionados | [docs/01-trabalhos-relacionados.md](docs/01-trabalhos-relacionados.md) |
| 2. Objetivos, metas e entregas | [docs/02-plano.md](docs/02-plano.md) |
| 2.5 Tecnologias e ferramentas | [docs/02-tecnologias-e-ferramentas.md](docs/02-tecnologias-e-ferramentas.md) |
| 3. Divisão de tarefas e cronograma | [docs/03-divisao-de-tarefas.md](docs/03-divisao-de-tarefas.md) |
| 4. Modelagem (diagramas) | [docs/04-modelagem.md](docs/04-modelagem.md) |
| 5. Documentação do código e da API | [docs/05-documentacao.md](docs/05-documentacao.md) |
| 6. Testes | [docs/06-testes.md](docs/06-testes.md) |
| 7. Demonstração | [docs/07-demonstracao.md](docs/07-demonstracao.md) |
| Relatório individual | [docs/pavincius.md](docs/pavincius.md) |
