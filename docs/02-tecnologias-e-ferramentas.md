# 2.5 Tecnologias e ferramentas

Cada tecnologia abaixo cumpre um papel definido na arquitetura descrita na seção 1.1.2. As versões vêm do `pom.xml` (a maioria é gerenciada pelo Spring Boot 4.1.3, usado como parent do projeto), do `docker-compose.yml` e do `gerador/uv.lock`.

## 2.5.1 Linguagem e build

| Tecnologia | Versão | Papel no projeto | Justificativa |
|---|---|---|---|
| Java | 21 | Linguagem do desktop, da API e do integrador | Um único ambiente e um único conjunto de ferramentas para os três módulos. |
| uv | 0.9.18 | Ambiente e dependências do gerador em Python | Instala o Python 3.11 e as bibliotecas nas versões travadas no `uv.lock`, com um comando só (`uv run`). |
| Maven | 3.9 ou superior | Build multi-módulo | Um `pom.xml` pai centraliza as versões, e um único comando compila e testa todos os módulos. |

## 2.5.2 Aplicativo desktop

| Tecnologia | Versão | Papel no projeto | Justificativa |
|---|---|---|---|
| JavaFX | 21.0.13 | Telas de cadastro de projetos, experimentos e execuções, e de promoção de uma execução a versão de modelo | Interface desktop em Java, com FXML separando a visão dos controladores (padrão MVC). |
| JPA / Hibernate ORM | 7.4.15.Final | Persistência das entidades do histórico de experimentos | Mapeia as classes do modelo relacional para tabelas por anotações, sem SQL escrito à mão no CRUD. O esquema vem de um `schema.sql` e o Hibernate só o valida, porque o dialeto SQLite não altera tabelas para criar chaves estrangeiras. |
| Hibernate Community Dialects | 7.4.15.Final | Dialeto SQLite para o Hibernate | O núcleo do Hibernate não traz dialeto para SQLite. Este módulo, publicado pelo projeto Hibernate com dialetos mantidos pela comunidade, fornece o `SQLiteDialect`. |
| SQLite JDBC (Xerial) | 3.53.4.0 | Driver de acesso ao SQLite | Embute o SQLite no próprio driver: o banco é um arquivo local e não precisa de servidor. |

## 2.5.3 Persistência e infraestrutura

| Tecnologia | Versão | Papel no projeto | Justificativa |
|---|---|---|---|
| SQLite | 3.53 (embutido no driver) | Banco relacional do desktop: projetos, experimentos, execuções, parâmetros e métricas | Fonte de verdade do histórico de experimentos, com chaves estrangeiras e transações, sem servidor para instalar. |
| MongoDB | 8.0 (imagem Docker) | Banco de documentos do catálogo: modelos, versões e datasets | Métricas que variam com a tarefa e listas de datasets ficam dentro do documento da versão, sem tabelas de associação nem migração de esquema. |
| Redis | 7.4 (imagem Docker) | Canal Pub/Sub dos eventos de promoção entre desktop e integrador | Mensageria leve e simples de operar. Limitação: o Pub/Sub não guarda mensagens, então um evento publicado com o integrador fora do ar se perde. |
| Docker Compose | n/a | Sobe MongoDB e Redis | Sobe o mesmo ambiente em qualquer máquina com um comando. O SQLite não entra no Compose porque roda dentro do desktop. |

## 2.5.4 Integração e API

| Tecnologia | Versão | Papel no projeto | Justificativa |
|---|---|---|---|
| Lettuce | 7.5.2 | Cliente Redis do desktop (publica os eventos e recebe o retorno) e do integrador (assina o canal de eventos, publica o retorno e grava a fila de erros) | Cliente Java assíncrono: a publicação não trava a tela, e o resultado do `PUBLISH` informa quantos assinantes receberam o evento. |
| Apache Camel | 4.22.3 | Rota do integrador: conferir o evento, garantir datasets e modelo, registrar a versão no catálogo e devolver o resultado ao desktop | Descreve roteamento e tradução como rotas declarativas, com nova tentativa e fila de mensagens com erro já previstas no framework. |
| Spring Boot | 4.1.3 | API REST do catálogo | Servidor web, injeção de dependências e configuração com pouco código de infraestrutura. |
| Spring Data MongoDB | 2026.0.3 (release train) | Documentos e repositórios do catálogo | Mapeia classes Java para documentos e gera as consultas mais comuns a partir dos nomes dos métodos. Os índices são criados na inicialização da API, porque o Spring Data MongoDB não os cria sozinho por padrão. |
| Bean Validation | Jakarta Validation 3.1.1 (Hibernate Validator 9.1.6) | Validação das requisições da API | Rejeita com HTTP 400 requisições com campos obrigatórios ausentes, antes de chegar ao banco. |
| Jackson | 3.1.8 | Conversão de eventos e respostas para JSON | Já faz parte do Spring Boot; o desktop usa a mesma biblioteca para manter o formato dos eventos idêntico nas duas pontas. |

## 2.5.5 Dados de exemplo

| Tecnologia | Versão | Papel no projeto | Justificativa |
|---|---|---|---|
| Python, pandas, PyArrow e Faker | Python 3.11, pandas 3.1.2, PyArrow 26.0.1, Faker 40.69.0 | Gerador de dados sintéticos de e-commerce: clientes, produtos, pedidos e itens de pedido | Ferramenta de apoio, fora do sistema. Segue o modelo de dados do tutorial [Building your modern data analytics stack with Python, Parquet, and DuckDB](https://www.kdnuggets.com/building-your-modern-data-analytics-stack-with-python-parquet-and-duckdb) (KDnuggets, 2026). |
| Apache Parquet | n/a | Formato dos arquivos de dataset referenciados no catálogo | Formato colunar e comprimido. O catálogo guarda o caminho, o número de linhas (lido do manifesto do gerador) e o *hash* SHA-256 de cada arquivo (calculado pelo desktop). |

## 2.5.6 Testes e qualidade

| Tecnologia | Versão | Papel no projeto | Justificativa |
|---|---|---|---|
| JUnit Jupiter | 6.0.3 | Testes unitários e de integração | Framework padrão de testes em Java, integrado ao Maven e ao CI. |
| Mockito | 5.23.0 | Dublês de dependências nos testes unitários | Isola as regras de domínio, como as transições de estágio, dos bancos e do Redis. |
| Testcontainers | 2.0.5 | Testes de integração com MongoDB e Redis reais | Sobe os serviços em containers durante o teste, em vez de simulá-los. |
| Awaitility | 4.3.0 | Esperas dos testes ponta a ponta | Espera uma condição ficar verdadeira, com prazo, em vez de pausas fixas: o teste não fica lento quando o sistema responde rápido nem falha por pouco quando demora. |
| pytest | 9.2.0 | Testes do gerador | Framework padrão de testes em Python. |
| SQLite em arquivo temporário | n/a | Testes de mapeamento JPA do desktop | O próprio SQLite é embutido, então os testes usam o banco real, sem trocar por outro banco em memória. |
| JaCoCo | 0.8.16 | Cobertura de testes | Gera o relatório de cobertura de cada módulo e um relatório agregado, que soma os testes ponta a ponta. |
| GitHub Actions | n/a | Integração contínua | Compila e roda os testes Java e os do gerador a cada pull request. |

## 2.5.7 Documentação

| Tecnologia | Versão | Papel no projeto | Justificativa |
|---|---|---|---|
| Springdoc OpenAPI | 3.1.1 | Especificação OpenAPI e Swagger UI da API | Gera a especificação a partir dos controladores e anotações. O `docs/openapi.yaml` é exportado de `/v3/api-docs.yaml` por um teste, que também confere se ele continua igual ao que a API gera (seção 5.3). |
| JavaDoc | n/a | Documentação do código | Documentação gerada a partir dos comentários das classes públicas. |
| PlantUML | 1.2026.10 | Diagramas de classes, componentes e sequência | Diagramas em texto (`.puml`), versionados no Git e revisados em pull request. |
| Markdown e Mermaid | n/a | Documentos do relatório e diagramas simples | Renderizados pelo GitHub sem ferramenta extra. |
