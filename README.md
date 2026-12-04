# MLRegistry — grupo 7

Trabalho final de Software para Persistência de Dados (2026-2).

O MLRegistry registra o ciclo de vida de modelos de aprendizado de máquina. Um aplicativo desktop (JavaFX + SQLite) guarda o histórico de experimentos e execuções de treino de cada cientista de dados. Uma API (Spring Boot + MongoDB) mantém o catálogo compartilhado de modelos, versões e datasets, com o estágio de cada versão (NENHUM, STAGING, PRODUCTION, ARCHIVED). Um integrador (Apache Camel + Redis Pub/Sub) leva as execuções promovidas do desktop para o catálogo. Os exemplos usam dados sintéticos de e-commerce em Apache Parquet.

## Como rodar

Requisitos: Java 21, Maven 3.9 ou superior e Docker.

```bash
docker compose up -d          # MongoDB e Redis, presos ao localhost
mvn verify                    # compila os quatro módulos e roda os testes
mvn install -DskipTests && mvn -pl desktop javafx:run   # abre o desktop
```

O desktop grava em `~/.mlregistry/mlregistry.db`. Para usar outro arquivo: `mvn -pl desktop javafx:run -Dmlregistry.db=/caminho/arquivo.db`.

## Documentação

| Seção | Arquivo |
|---|---|
| 1.1 Introdução | [docs/01-introducao.md](docs/01-introducao.md) |
| 1.2 Trabalhos relacionados | [docs/01-trabalhos-relacionados.md](docs/01-trabalhos-relacionados.md) |
| 2. Objetivos, metas e entregas | [docs/02-plano.md](docs/02-plano.md) |
| 2.5 Tecnologias e ferramentas | [docs/02-tecnologias-e-ferramentas.md](docs/02-tecnologias-e-ferramentas.md) |
| 3. Divisão de tarefas e cronograma | [docs/03-divisao-de-tarefas.md](docs/03-divisao-de-tarefas.md) |
| 4. Modelagem (diagramas) | [docs/04-modelagem.md](docs/04-modelagem.md) |
