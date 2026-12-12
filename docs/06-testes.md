# 6. Testes

Os testes Java usam JUnit Jupiter e AssertJ e rodam no `mvn verify`. Os do gerador usam o pytest. A regra é testar contra os bancos e o Redis de verdade sempre que o comportamento depender deles:

- **Desktop:** grava num arquivo SQLite temporário, criado e apagado a cada teste, com o mesmo `schema.sql` e o Hibernate em modo `validate`.
- **API:** os testes de serviço e de índices usam o MongoDB do Docker Compose, num banco separado (`mlregistry_teste`). No CI, usam o MongoDB que o job sobe como serviço.
- **Redis:** os testes que dependem dele sobem um Redis em container, com Testcontainers:
  - o publicador e o assinante do retorno, no desktop;
  - o assinante, a fila de erros e o retorno, no integrador.

  A seção 3.2 tinha passado o Testcontainers para a entrega final, mas ele entrou na P10, porque o resultado do `PUBLISH` só pode ser conferido com um Redis de verdade.
- **Ponta a ponta:** o módulo `e2e` junta tudo num processo só:
  - a API Spring Boot numa porta livre;
  - a rota Camel do integrador;
  - o desktop sem a tela, sobre um SQLite novo;
  - o Redis e o MongoDB, os dois em containers.

Dublês aparecem em três lugares, sempre para conferir uma camada sem depender da de baixo:
- **Controladores da API:** os testes simulam o serviço com Mockito (`@WebMvcTest`), para conferir os códigos HTTP e os corpos de resposta sem depender do banco.
- **Serviço de promoção do desktop:** os testes trocam o Redis por um publicador escrito no próprio teste, que devolve o número de assinantes ou falha, para cobrir cada desfecho da promoção.
- **Rota do integrador:** os testes trocam a API por um catálogo em memória (`CatalogoFalso`) e a fila de erros por uma lista, para provocar cada resposta da API, inclusive as falhas que passam numa nova tentativa.

Os dois clientes HTTP da API, o do integrador e o do desktop, são testados contra um servidor HTTP local do JDK, que devolve as respostas de cada caso.

## 6.1 Como rodar

```bash
docker compose up -d   # MongoDB, usado pelos testes da API
mvn verify             # todos os módulos Java, com o relatório de cobertura
cd gerador && uv run pytest
```

- **Sem o MongoDB do Compose:** os testes de serviço e de índices da API falham ao conectar.
- **Sem Docker:**
  - as classes de teste do Redis são puladas (`@Testcontainers(disabledWithoutDocker = true)`), em vez de falhar;
  - os testes ponta a ponta falham, porque não fazem sentido sem os serviços.
- **Um módulo ou uma classe só:** `mvn -pl desktop test` ou `mvn -pl desktop test -Dtest=PromocaoRepositorioTest`. Os módulos de que ele depende precisam estar instalados (`mvn install -DskipTests`).

## 6.2 O que cada módulo testa

São 286 testes: 272 Java e 14 do gerador.

| Módulo | Testes |
|---|---|
| `comum` | 33 |
| `api` | 75 |
| `desktop` | 116 |
| `integrador` | 43 |
| `e2e` | 5 |
| `gerador` | 14 |

A contagem é do `mvn clean verify` e do `uv run pytest` na branch da F10 (#43), e todos passam. O CI roda os mesmos testes a cada pull request (seção 5.5).

**`comum` (33)**

| Classe | Testes | O que cobre |
|---|---|---|
| `EstagioTest` | 20 | As 16 combinações de estágio de origem e destino, comparadas com o diagrama da seção 4.5, e o destino nulo a partir de cada estágio |
| `EventoVersaoPromovidaTest` | 8 | Leitura do exemplo da seção 4.4, ida e volta pelo JSON, datas em ISO-8601, campos desconhecidos ignorados, `numLinhas` nulo, JSON inválido e o literal `null` |
| `EventoVersaoRegistradaTest` | 5 | Leitura do exemplo de retorno da seção 4.4, retorno montado a partir da promoção, ida e volta pelo JSON, retorno sem versão e o literal `null` |

**`api` (75)**

| Classe | Testes | O que cobre |
|---|---|---|
| `CatalogoMongoTest` | 11 | Índices únicos da seção 4.3 no MongoDB, inclusive o índice parcial da origem (várias versões sem origem são aceitas, duas com a mesma origem não), numeração de versões de um em um e as consultas dos repositórios |
| `ModeloServicoTest` | 11 | Nome repetido, alteração que não mexe na numeração, remoção do modelo com as suas versões, modelo inexistente |
| `VersaoServicoTest` | 12 | Versões criadas em NENHUM com números seguidos, cópia do dataset encontrado pelo *hash*, origem repetida e dataset não cadastrado sem gastar número, chaves com ponto, ciclo de estágios, transição inválida que não grava e busca pela origem |
| `DatasetServicoTest` | 5 | Cadastro com e sem número de linhas, *hash* repetido, nome e versão repetidos, filtro por *hash* |
| `ModeloControladorTest` | 10 | Códigos e corpos dos endpoints de modelos: 201 com `Location`, 204, 400 apontando o campo, 404 e 409 |
| `VersaoControladorTest` | 18 | Endpoints de versões: 400 para estágio desconhecido, *hash* mal formado e busca pela origem sem instalação, com instalação em branco ou com execução não numérica; 404; 409 para origem repetida e alteração simultânea; 422 para transição inválida |
| `DatasetControladorTest` | 7 | Endpoints de datasets: número de linhas ausente aceito, 400 para número negativo e JSON quebrado, 409 para *hash* repetido e para cadastro simultâneo barrado pelo índice |
| `OpenApiTest` | 1 | A especificação que a API gera é igual ao `docs/openapi.yaml` (seção 5.3) |

**`desktop` (116)**

| Classe | Testes | O que cobre |
|---|---|---|
| `BancoSqliteTest` | 9 | Chaves estrangeiras ligadas em cada conexão e declaradas no esquema, recusa de experimento de projeto inexistente e de métrica de execução inexistente, cascata, datas em ISO-8601, espera por bloqueio e dados mantidos ao reabrir |
| `MapeamentoTest` | 6 | Execução, parâmetro, métrica, dataset, vínculo e promoção gravados e lidos pelo Hibernate, inclusive número de linhas acima de 2³¹ ou ausente e promoção que começa `PENDENTE` |
| `RepositorioTest` | 16 | Repositório genérico: gravar, buscar, alterar, remover e listar; unicidades traduzidas em mensagens; referência inexistente; dataset em uso que não pode ser removido; remoção do projeto em cascata |
| `ProjetoRepositorioTest`, `ExperimentoRepositorioTest` | 3 e 4 | Nome repetido (no projeto, para experimentos), mesmo nome em outro projeto, alteração e ordem da listagem |
| `ExecucaoRepositorioTest` | 9 | Execução gravada com parâmetros, métricas e datasets numa transação só; dataset inexistente desfaz a execução inteira; alteração de execução removida |
| `DatasetRepositorioTest` | 8 | *Hash* e nome e versão repetidos; dataset usado por execução não pode ser removido nem trocar de arquivo |
| `InstalacaoRepositorioTest` | 2 | UUID criado na primeira consulta e mantido ao reabrir |
| `PromocaoRepositorioTest` | 12 | Promoção gravada como `PENDENTE` com o evento completo; execução promovida duas vezes, removida ou sem artefato; pendentes da mais antiga para a mais nova; versão e estágio do catálogo gravados só na promoção certa; remoção recusada da execução, do experimento e do projeto com execução promovida |
| `ServicoPromocaoTest` | 12 | Promoção `ENVIADO` com assinante, `PENDENTE` sem assinante e com o Redis fora do ar; reenvio do mesmo evento, da mais antiga para a mais nova, que para no primeiro sem assinante ou com o Redis fora do ar |
| `ServicoRetornoTest` | 8 | Retorno aplicado só com a mesma instalação e o mesmo `eventoId`, retorno repetido que não muda nada, tipo desconhecido; sincronização que acha o retorno perdido e o estágio mudado no catálogo, e a API fora do ar |
| `ClienteCatalogoTest` | 4 | Leitura das versões da instalação pela API, e erro, resposta inesperada e API fora do ar tratados como catálogo indisponível |
| `PublicadorRedisTest` | 4 | Num Redis de verdade: resultado do `PUBLISH` sem e com assinante, Redis fora do ar e Redis que cai com a conexão aberta, os dois falhando em menos de 5 s |
| `AssinanteRetornoTest` | 1 | Num Redis de verdade: o retorno publicado chega, e uma falha ao aplicar um retorno não derruba a assinatura |
| `HashSha256Test` | 4 | *Hash* conferido com valores conhecidos, arquivo vazio, arquivo maior que o *buffer* e arquivo inexistente |
| `CamposTest` | 14 | Leitura dos campos dos formulários: obrigatórios, números com ponto ou vírgula, datas no formato brasileiro, fim antes do início |

**`integrador` (43)**

| Classe | Testes | O que cobre |
|---|---|---|
| `RotaDePromocaoTest` | 16 | Evento novo cadastra datasets, modelo e versão; o que já existe é reaproveitado; evento repetido não cria versão nem vira erro e devolve a versão existente; mensagem inválida não chega ao catálogo; retorno publicado, e falha no retorno que não vai para a fila; API fora do ar e 5xx que passam numa nova tentativa; falha que esgota as tentativas; 400, 404 e 422 direto para a fila; um evento na fila não interrompe os próximos |
| `ClienteCatalogoTest` | 13 | Cada chamada à API contra um servidor HTTP local: consultas, cadastros e criação da versão com a origem; erros com o status e o detalhe do `problem+json`, inclusive os campos inválidos; API fora do ar e API que demora mais que o limite |
| `FilaDeErrosRedisTest` | 5 | Num Redis de verdade: entrada com o erro e a mensagem original, a mais antiga sai primeiro, reprocessamento que esvazia a fila, evento que falha de novo volta para a fila depois de uma tentativa só |
| `ProcessadorDeEventosTest` | 5 | Linha de log do evento válido e avisos para JSON inválido, mensagem `null`, tipo e versão de esquema desconhecidos, conferidos com um *appender* do Logback |
| `AssinanteRedisTest` | 3 | Num Redis de verdade: a mensagem publicada chega, uma falha ao processar uma mensagem não derruba a assinatura, e depois de fechar ninguém mais recebe |
| `RetornoRedisTest` | 1 | Num Redis de verdade: o retorno chega a quem assina `mlregistry.retorno` |

**`e2e` (5)**

| Teste | O que cobre |
|---|---|
| `promocaoViraVersaoNoCatalogoEVoltaAoDesktop` | A execução promovida vira versão com a mesma origem e os mesmos *hashes*, e o desktop grava o `versaoId` recebido pelo retorno |
| `mesmoEventoPublicadoDeNovoNaoCriaOutraVersao` | O mesmo JSON publicado de novo não cria outra versão |
| `promocaoComOIntegradorParadoFicaPendenteEEReenviadaQuandoEleVolta` | Com o integrador parado, a promoção fica `PENDENTE`; com ele de volta, o reenvio registra a versão com o mesmo `eventoId` |
| `eventoQueAApiRecusaVaiParaAFilaDeErrosSemNovasTentativas` | Um dataset sem nome recebe 400 da API, e o evento vai para a fila de erros depois de uma tentativa só, com o campo inválido na mensagem |
| `estagioMudadoNaApiChegaAoDesktopPelaSincronizacao` | O estágio mudado por `PATCH` na API chega ao desktop pela sincronização |

**`gerador` (14)**

Os testes rodam o gerador com tamanhos pequenos numa pasta temporária e conferem:
- o manifesto, com o número de linhas e o SHA-256 de cada arquivo;
- o esquema e a compressão Snappy dos Parquet;
- os mesmos arquivos para a mesma semente;
- a integridade referencial entre pedidos, clientes, itens e produtos;
- o total do pedido igual à soma dos itens;
- os valores dentro dos domínios;
- nenhum pedido anterior ao cadastro do cliente;
- a versão no nome dos arquivos;
- os argumentos inválidos.

## 6.3 Cobertura

Relatório agregado do JaCoCo (seção 5.5), que soma os testes de cada módulo e os ponta a ponta:

| Módulo | Linhas | Ramos |
|---|---|---|
| `comum` | 97,2% | 86,4% |
| `api` | 98,1% | 90,0% |
| `integrador` | 80,4% | 70,4% |
| `desktop` | 49,0% | 38,8% |
| **Total** | **62,2%** | **50,9%** |

Os dois números baixos vêm do código que só roda com a interface ou como processo:
- **Desktop:** as telas JavaFX (controladores, `MLRegistryApp` e `Launcher`) são 703 das 1.352 linhas e não têm teste automatizado (seção 6.5). Sem elas, o desktop tem 95,8% das linhas e 93,7% dos ramos cobertos.
- **Integrador:** o `IntegradorApp`, o `main` que conecta ao Redis e sobe o Camel, não é exercitado. O módulo `e2e` monta as mesmas peças sem passar por ele. Sem ele, o integrador tem 95,1% das linhas e 82,6% dos ramos cobertos.

## 6.4 Metas da seção 2.3

| Meta | Situação na entrega final |
|---|---|
| Regras de estágio | Coberta. `EstagioTest` confere as 16 combinações, e `VersaoServicoTest` e `VersaoControladorTest` conferem que a transição inválida não grava e devolve 422. |
| Integridade relacional | Coberta. `BancoSqliteTest` grava uma métrica de uma execução inexistente, o exemplo da meta, e o SQLite recusa por chave estrangeira. |
| Promoção sem integrador | Coberta. `ServicoPromocaoTest` mostra a promoção `PENDENTE` sem assinante e com o Redis fora do ar, e o teste ponta a ponta faz o mesmo com o integrador parado. |
| Reenvio | Coberta. `ServicoPromocaoTest` reenvia o mesmo evento, e `promocaoComOIntegradorParadoFicaPendenteEEReenviadaQuandoEleVolta` confere que a versão criada tem o `eventoId` da promoção. |
| Sincronização | Coberta. `promocaoViraVersaoNoCatalogoEVoltaAoDesktop` confere a origem da versão e o `versaoId` gravado no desktop pelo retorno, e `estagioMudadoNaApiChegaAoDesktopPelaSincronizacao` confere a sincronização ao abrir. `ServicoRetornoTest` cobre os retornos que devem ser ignorados. |
| Idempotência | Coberta. `RotaDePromocaoTest` confere que o 409 não cria versão nem vira erro, e `mesmoEventoPublicadoDeNovoNaoCriaOutraVersao`, o mesmo com a API de verdade. |
| Tratamento de falhas | Coberta. Em `RotaDePromocaoTest`: <ul><li>a falha que esgota as 3 novas tentativas vai para a fila;</li><li>400, 404 e 422 vão direto, com o erro registrado.</li></ul> `FilaDeErrosRedisTest` confere a fila e o reprocessamento num Redis de verdade, e `eventoQueAApiRecusaVaiParaAFilaDeErrosSemNovasTentativas`, o caminho inteiro. |
| Rastreabilidade dos dados | Coberta. `HashSha256Test` confere o cálculo do desktop. O teste ponta a ponta confere que os *hashes* gravados no catálogo são os do desktop. No ensaio da seção 7.3, o *hash* calculado pelo desktop bateu com o do manifesto do gerador. |

## 6.5 Telas do desktop

As telas JavaFX não têm teste automatizado: a regra delas fica nos repositórios e serviços, que têm. A verificação foi um roteiro descartável que abre a janela real do `MLRegistryApp`, aciona os botões pelo JavaFX e confere o resultado na tela e no SQLite.

| Quando | O que o roteiro conferiu | Onde está o resultado |
|---|---|---|
| P9 | O cadastro em cada aba | PR #18 |
| P10 | A promoção em quatro cenários: integrador ouvindo, integrador parado, porta do Redis fechada e servidor que não responde | PR #20 |
| F4 e F5 | O reenvio e o retorno, com a API e o integrador de verdade, acionando os serviços do desktop sem abrir a janela | PRs #32 e #34 |
| F9 | O ensaio completo da demonstração: <ul><li>cadastro;</li><li>promoção;</li><li>sincronização;</li><li>integrador parado;</li><li>evento repetido;</li><li>API fora do ar com reprocessamento.</li></ul> | Seção 7.3 |

## 6.6 Limitações

- **Telas:** não há teste automatizado das telas, como descrito na seção 6.5. O ensaio da F9 achou um problema que um teste de serviço não acharia: na largura padrão da janela, a coluna Promoção fica fora da área visível.
- **MongoDB:** os testes da API dependem do MongoDB do Compose, ou do serviço do job no CI. Os testes ponta a ponta já sobem o próprio MongoDB com o Testcontainers.
- **`IntegradorApp`:** a classe que liga as peças do integrador não tem teste próprio. O ensaio da seção 7.3 a exercitou nos dois modos, ouvindo e reprocessando.
