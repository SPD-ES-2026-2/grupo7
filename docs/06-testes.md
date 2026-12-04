# 6. Testes

Os testes usam JUnit Jupiter e AssertJ e rodam no `mvn verify`. A regra é testar contra os bancos e o Redis de verdade sempre que o comportamento depender deles:

- o desktop grava num arquivo SQLite temporário, criado e apagado a cada teste, com o mesmo `schema.sql` e o Hibernate em modo `validate`;
- os testes de serviço e de índices da API usam o MongoDB do Docker Compose, num banco separado (`mlregistry_teste`);
- o publicador do desktop e o assinante do integrador usam um Redis em container, com Testcontainers. A seção 3.2 tinha passado o Testcontainers para a entrega final, mas ele entrou na P10, porque o resultado do `PUBLISH` só pode ser conferido com um Redis de verdade.

Dublês aparecem em dois lugares. Os testes de controlador da API simulam o serviço com Mockito (`@WebMvcTest`), para conferir os códigos HTTP e os corpos de resposta sem depender do banco. Os testes do serviço de promoção do desktop trocam o Redis por um publicador escrito no próprio teste, que devolve o número de assinantes ou falha, para cobrir cada desfecho da promoção.

## 6.1 Como rodar

```bash
docker compose up -d   # MongoDB, usado pelos testes da API
mvn verify
```

- Sem o MongoDB do Compose, os testes de serviço e de índices da API falham ao conectar.
- As classes que usam Testcontainers são puladas quando não há Docker (`@Testcontainers(disabledWithoutDocker = true)`), em vez de falhar.
- Para rodar um módulo ou uma classe: `mvn -pl desktop test` ou `mvn -pl desktop test -Dtest=PromocaoRepositorioTest`. O módulo `comum` precisa estar instalado (`mvn install -DskipTests`).

## 6.2 O que cada módulo testa

São 194 testes: 28 no `comum`, 67 na `api`, 91 no `desktop` e 8 no `integrador`. Como os pull requests ainda não foram mesclados, a contagem foi feita em cada branch: a `api` na branch da P6 (#12) e os outros módulos na branch da P10 (#20), com `mvn clean verify`. Todos passam.

**`comum` (28)**

| Classe | Testes | O que cobre |
|---|---|---|
| `EstagioTest` | 20 | As 16 combinações de estágio de origem e destino, comparadas com o diagrama da seção 4.5, e o destino nulo a partir de cada estágio |
| `EventoVersaoPromovidaTest` | 8 | Leitura do exemplo da seção 4.4, ida e volta pelo JSON, datas em ISO-8601, campos desconhecidos ignorados, `numLinhas` nulo, JSON inválido e o literal `null` |

**`api` (67)**

| Classe | Testes | O que cobre |
|---|---|---|
| `CatalogoMongoTest` | 11 | Índices únicos da seção 4.3 no MongoDB, inclusive o índice parcial da origem (várias versões sem origem são aceitas, duas com a mesma origem não), numeração de versões de um em um e as consultas dos repositórios |
| `ModeloServicoTest` | 11 | Nome repetido, alteração que não mexe na numeração, remoção do modelo com as suas versões, modelo inexistente |
| `VersaoServicoTest` | 11 | Versões criadas em NENHUM com números seguidos, cópia do dataset encontrado pelo *hash*, origem repetida e dataset não cadastrado sem gastar número, chaves com ponto, ciclo de estágios e transição inválida que não grava |
| `DatasetServicoTest` | 4 | Cadastro, *hash* repetido, nome e versão repetidos, filtro por *hash* |
| `ModeloControladorTest` | 10 | Códigos e corpos dos endpoints de modelos: 201 com `Location`, 204, 400 apontando o campo, 404 e 409 |
| `VersaoControladorTest` | 13 | Endpoints de versões: 400 para estágio desconhecido e *hash* mal formado, 404, 409 para origem repetida e alteração simultânea, 422 para transição inválida |
| `DatasetControladorTest` | 7 | Endpoints de datasets: 400 para número de linhas negativo ou ausente e JSON quebrado, 409 para *hash* repetido e para cadastro simultâneo barrado pelo índice |

**`desktop` (91)**

| Classe | Testes | O que cobre |
|---|---|---|
| `BancoSqliteTest` | 8 | Chaves estrangeiras ligadas em cada conexão e declaradas no esquema, recusa de experimento de projeto inexistente, cascata, datas em ISO-8601, espera por bloqueio e dados mantidos ao reabrir |
| `MapeamentoTest` | 6 | Execução, parâmetro, métrica, dataset, vínculo e promoção gravados e lidos pelo Hibernate, inclusive número de linhas acima de 2³¹ ou ausente e promoção que começa `PENDENTE` |
| `RepositorioTest` | 16 | Repositório genérico: gravar, buscar, alterar, remover e listar; unicidades traduzidas em mensagens; referência inexistente; dataset em uso que não pode ser removido; remoção do projeto em cascata |
| `ProjetoRepositorioTest`, `ExperimentoRepositorioTest` | 3 e 4 | Nome repetido (no projeto, para experimentos), mesmo nome em outro projeto, alteração e ordem da listagem |
| `ExecucaoRepositorioTest` | 9 | Execução gravada com parâmetros, métricas e datasets numa transação só; dataset inexistente desfaz a execução inteira; alteração de execução removida |
| `DatasetRepositorioTest` | 8 | *Hash* e nome e versão repetidos; dataset usado por execução não pode ser removido nem trocar de arquivo |
| `InstalacaoRepositorioTest` | 2 | UUID criado na primeira consulta e mantido ao reabrir |
| `PromocaoRepositorioTest` | 7 | Promoção gravada como `PENDENTE` com o evento completo, execução promovida duas vezes, execução removida, e a remoção recusada da execução, do experimento e do projeto com execução promovida |
| `ServicoPromocaoTest` | 6 | `ENVIADO` com assinante, `PENDENTE` sem assinante e com o Redis fora do ar, entrega cujo `ENVIADO` não pôde ser gravado, nada publicado quando a promoção é recusada |
| `PublicadorRedisTest` | 4 | Num Redis de verdade: resultado do `PUBLISH` sem e com assinante, Redis fora do ar e Redis que cai com a conexão aberta, os dois falhando em menos de 5 s |
| `HashSha256Test` | 4 | *Hash* conferido com valores conhecidos, arquivo vazio, arquivo maior que o *buffer* e arquivo inexistente |
| `CamposTest` | 14 | Leitura dos campos dos formulários: obrigatórios, números com ponto ou vírgula, datas no formato brasileiro, fim antes do início |

**`integrador` (8)**

| Classe | Testes | O que cobre |
|---|---|---|
| `ProcessadorDeEventosTest` | 5 | Linha de log do evento válido e avisos para JSON inválido, mensagem `null`, tipo e versão de esquema desconhecidos, conferidos com um *appender* do Logback |
| `AssinanteRedisTest` | 3 | Num Redis de verdade: a mensagem publicada chega, uma falha ao processar uma mensagem não derruba a assinatura, e depois de fechar ninguém mais recebe |

## 6.3 Metas da seção 2.3

| Meta | Situação na entrega parcial |
|---|---|
| Regras de estágio | Coberta. `EstagioTest` confere as 16 combinações, e `VersaoServicoTest` e `VersaoControladorTest` conferem que a transição inválida não grava e devolve 422. |
| Integridade relacional | Coberta pela mesma regra em outra tabela. `BancoSqliteTest` grava um experimento de um projeto inexistente e o SQLite recusa por chave estrangeira; `RepositorioTest` faz o mesmo pelo Hibernate. Não há um teste com uma métrica de execução inexistente, o exemplo citado na meta. |
| Promoção sem integrador | Coberta. `ServicoPromocaoTest` mostra a promoção `PENDENTE` sem assinante e com o Redis fora do ar, e o roteiro da seção 6.4 conferiu o mesmo com o integrador parado. |
| Rastreabilidade dos dados (parte do desktop) | Coberta. `HashSha256Test` confere o cálculo com valores conhecidos, e `PromocaoRepositorioTest`, que o *hash* gravado vai no evento. A comparação com o catálogo fica para a entrega final. |
| Reenvio, sincronização, idempotência e tratamento de falhas | Entrega final (F2 a F5 e F7). |

## 6.4 Telas do desktop

As telas JavaFX não têm teste automatizado: a regra delas fica nos repositórios e serviços, que têm. Para a P9 e a P10, a verificação foi um roteiro descartável que abre a janela real do `MLRegistryApp`, aciona os botões pelo JavaFX e confere o resultado na tela e no SQLite.

O roteiro da P10 rodou com o Redis do Docker Compose e o integrador ligado, em quatro cenários:

- integrador ouvindo: a promoção ficou Enviada, e o evento apareceu no log do integrador;
- integrador parado: ficou Pendente;
- porta do Redis fechada: ficou Pendente;
- servidor que aceita a conexão e não responde: ficou Pendente em cerca de 4 s, e a tela respondeu durante a espera.

Os resultados de cada roteiro estão nos pull requests #18 e #20.

## 6.5 Limitações

- A integração contínua (GitHub Actions) e o relatório de cobertura (JaCoCo) ficam para a entrega final (F8). Até lá, os testes rodam na máquina de quem abre o pull request, e o resultado vai na descrição dele.
- Os testes da API dependem do MongoDB do Compose estar de pé. Os testes ponta a ponta da entrega final (F7) sobem o Redis e o MongoDB com o Testcontainers, como já é feito com o Redis.
- Não há teste automatizado das telas, como descrito na seção 6.4.
