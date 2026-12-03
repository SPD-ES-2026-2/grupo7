# 3. Divisão de tarefas

## 3.1 Equipe e forma de trabalho

O grupo 7 tem um integrante, responsável por todos os módulos. Mesmo sem divisão entre pessoas, o trabalho segue um fluxo rastreável:

- uma issue por tarefa das tabelas abaixo, com o identificador no título (por exemplo, `P5 — API: serviços, controladores e erros`);
- uma branch por issue, no formato `feat/<número>-<resumo>`;
- um pull request por branch, com `Closes #<número>`, descrição do que mudou e de como foi testado;
- commits pequenos, no formato `<tipo>: <descrição>` (`feat`, `fix`, `docs`, `test`, `chore`);
- relatório individual em `docs/<nome>.md`, atualizado a cada pull request com a data, o commit ou PR, o que foi entregue e o que ficou pendente.

## 3.2 Tarefas da entrega parcial (05/12/2026)

| # | Tarefa | Dia | Horas | Depende de | Pronta quando |
|---|---|---|---|---|---|
| P0 | Conseguir permissão de escrita no repositório e publicar as seções 1.1 e 2.5 | qua 02/12 | 0,5 | — | PR mesclado na `main` |
| P1 | POM pai (Java 21) com os módulos `comum`, `api`, `desktop` e `integrador`; `docker-compose.yml` com MongoDB e Redis | qua 02/12 | 1 | — | `mvn verify` passa e `docker compose up` sobe os dois serviços |
| P2 | Teste de viabilidade do desktop: `schema.sql` com chaves estrangeiras na própria tabela, Hibernate em modo `validate` e uma janela JavaFX que grava e lê um projeto (limite de 1,5 h) | qua 02/12 | 1,5 | P1 | `PRAGMA foreign_key_list` mostra as chaves e a janela grava; ou a troca para ORMLite está decidida e registrada na seção 2.5 |
| P3 | `comum`: enum `Estagio` com a regra de transição e teste das 16 combinações; registro do evento canônico com teste de serialização | qua 02/12 | 1,5 | P1 | Testes passam |
| P4 | API: documentos e repositórios de modelos, versões e datasets; criação dos índices da seção 4.3 na inicialização | qui 03/12 | 1,5 | P3 | Aplicação sobe no MongoDB do Compose e os índices aparecem no `mongosh` |
| P5 | API: endpoints da seção 4.7, DTOs, Bean Validation, tratamento de erros (400, 404, 409, 422) e Swagger UI | qui 03/12 | 2,5 | P4 | Todos os endpoints aparecem no Swagger e respondem com os códigos previstos |
| P6 | Testes da API: controladores com serviço simulado (Mockito) e testes de repositório no MongoDB do Compose | qui 03/12 | 1 | P5 | `mvn verify` passa com os testes |
| P7 | Seção 1.2 (trabalhos relacionados) | qui 03/12 | 1 | — | Seção publicada por PR |
| P8 | Desktop: entidades JPA, tabela `instalacao` e repositório genérico; testes em SQLite temporário (CRUD, cascata, unicidade e chave estrangeira) | sex 04/12 | 2,5 | P2 | Testes passam |
| P9 | Desktop: telas de projeto, experimento, execução e dataset (o *hash* SHA-256 é calculado ao escolher o arquivo); parâmetros e métricas em tabela no formulário | sex 04/12 | 3 | P8 | CRUD completo pelas telas |
| P10 | Promoção: grava o evento em `promocao`, publica via Lettuce e só marca `ENVIADO` se algum assinante recebeu; integrador assina o canal e registra o evento no log | sáb 05/12 | 1,5 | P3, P9 | Promover uma execução faz o evento aparecer no log do integrador; sem integrador, a promoção fica `PENDENTE` |
| P11 | Seções 4 (gerar os `.svg` dos diagramas e completar o texto), 5 (README, JavaDoc e Swagger) e 6 (testes) | sáb 05/12 | 1,5 | P6, P8 | Seções publicadas por PR |
| P12 | Relatório individual | sáb 05/12 | 0,5 | — | Arquivo publicado com o histórico dos PRs |

O total é de 19,5 horas. Integração contínua e Testcontainers já foram passados para a entrega final para caber no prazo.

**Ponto de decisão, quinta à noite:** se P4 a P6 não estiverem prontas, o desktop é reduzido antes de começar a P8: o experimento deixa de ser entidade e vira um campo da execução, e a tela de datasets fica para a entrega final. Feito nesse momento, o corte economiza cerca de 2 horas de P8 e P9.

**Horário de entrega:** se a entrega de sábado for de manhã, a P11 passa para sexta à noite.

## 3.3 Cronograma da entrega parcial

```mermaid
gantt
    title Entrega parcial (02 a 05/12/2026)
    dateFormat YYYY-MM-DD
    axisFormat %d/%m
    tickInterval 1day
    section Base
    P0 Acesso ao repositório           :crit, p0, 2026-12-02, 1d
    P1 POM pai e Compose               :p1, 2026-12-02, 1d
    P2 Viabilidade JavaFX e SQLite     :crit, p2, 2026-12-02, 1d
    P3 Estagio e evento canônico       :p3, 2026-12-02, 1d
    section API
    P4 Documentos e índices            :p4, 2026-12-03, 1d
    P5 Endpoints e erros               :p5, 2026-12-03, 1d
    P6 Testes da API                   :p6, 2026-12-03, 1d
    P7 Seção 1.2                       :p7, 2026-12-03, 1d
    section Desktop
    P8 Entidades JPA e testes          :p8, 2026-12-04, 1d
    P9 Telas de CRUD                   :p9, 2026-12-04, 1d
    section Fechamento
    P10 Promoção e integrador          :crit, p10, 2026-12-05, 1d
    P11 Seções 4 a 6                   :p11, 2026-12-05, 1d
    P12 Relatório individual           :p12, 2026-12-05, 1d
```

## 3.4 Tarefas da entrega final

| # | Tarefa | Horas | Depende de |
|---|---|---|---|
| F1 | Rota Apache Camel: assina o Redis, converte para o modelo canônico e chama a API: garante cada dataset pelo *hash*, garante o modelo pelo nome e cria a versão com a origem | 4 | P10 |
| F2 | Idempotência: resposta 409 da API (origem já registrada) tratada como evento já processado | 1 | F1 |
| F3 | Novas tentativas (3, com espera crescente) para 5xx e timeout; 400 e 422 vão direto para a fila `mlregistry.dlq`; comando de reprocessamento | 3 | F1 |
| F4 | Reenvio das promoções `PENDENTE`, com o JSON guardado em `promocao` | 2 | P10 |
| F5 | Retorno ao desktop: o integrador publica `versaoId` e estágio em `mlregistry.retorno`, e o desktop grava em `promocao`; ao abrir, o desktop consulta a API para atualizar as que perdeu | 3 | F1 |
| F6 | Gerador Python (3.11, via `uv`) de clientes, produtos, pedidos e itens de pedido em Parquet, com manifesto JSON das linhas | 2 | P9 |
| F7 | Testes ponta a ponta com Redis e MongoDB em Testcontainers | 4 | F1–F5 |
| F8 | Integração contínua (GitHub Actions), relatório de cobertura (JaCoCo) e exportação do `openapi.yaml` | 1,5 | P5 |
| F9 | Roteiro e ensaio da demonstração | 2 | F1–F6 |
| F10 | Atualização das seções 4, 5 e 6 | 2 | F7 |

## 3.5 Riscos e planos alternativos

| Risco | Plano alternativo |
|---|---|
| A conta usada para publicar tem só permissão de leitura no repositório (verificado em 02/12) | Pedir permissão de escrita ao professor em 02/12. Até lá, trabalhar em branches locais; se o acesso não vier, publicar por fork da mesma conta com pull request |
| JavaFX em projeto Maven com vários módulos | Sem `module-info`; uma classe `Launcher` como ponto de entrada; plugin do JavaFX só no módulo `desktop` |
| O dialeto SQLite do Hibernate não altera tabelas, então não criaria as chaves estrangeiras | Resolvido na P2 (02/12): `schema.sql` escrito à mão, Hibernate em modo `validate` e ids `Long` mapeados como `INTEGER` com `@JdbcTypeCode`; o ORMLite não foi necessário |
| O Spring Data MongoDB não cria índices sozinho por padrão | Criar os índices na inicialização da API, com `IndexOperations` |
| Componente Redis do Camel | Assinante Lettuce que entrega o evento a uma rota `direct:` do Camel |
| Plugin Maven do Springdoc exige a aplicação no ar durante o build | Exportar com `curl` em `/v3/api-docs.yaml` |
| Python do sistema é 3.9.6 | Usar o Python 3.11 do Homebrew por meio do `uv` |
| Contar linhas de Parquet em Java traz dependências do Hadoop | O gerador grava o número de linhas no manifesto; o *hash* é calculado pelo desktop |
| Horário da entrega de sábado desconhecido | Confirmar com o professor; se for de manhã, adiantar a P11 para sexta |
