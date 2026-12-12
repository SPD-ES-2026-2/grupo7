# Relatório de PAVincius

**Papel no projeto** — Único integrante do grupo 7 (seção 3.1 de [docs/03-divisao-de-tarefas.md](03-divisao-de-tarefas.md)). Responsável por todos os módulos (`comum`, `api`, `desktop`, `integrador` e `e2e`), pelo gerador em Python, pela documentação e pelo fluxo de issues, branches e pull requests. No GitHub e nos commits, aparece como `PAVincius`.

## Resumo da entrega parcial

| Tarefa | Issue | Pull request | Aberto em | Base do PR |
|---|---|---|---|---|
| P0 Permissão de escrita e seções 1.1 e 2.5 | — | [#6](https://github.com/SPD-ES-2026-2/grupo7/pull/6) | 02/12/2026 | `main` |
| P1 Estrutura Maven e Docker Compose | [#1](https://github.com/SPD-ES-2026-2/grupo7/issues/1) | [#5](https://github.com/SPD-ES-2026-2/grupo7/pull/5) | 02/12/2026 | `main` |
| P2 Viabilidade do desktop | [#3](https://github.com/SPD-ES-2026-2/grupo7/issues/3) | [#8](https://github.com/SPD-ES-2026-2/grupo7/pull/8) | 02/12/2026 | P1 |
| P3 Estágio e evento canônico | [#2](https://github.com/SPD-ES-2026-2/grupo7/issues/2) | [#7](https://github.com/SPD-ES-2026-2/grupo7/pull/7) | 02/12/2026 | P1 |
| P4 Documentos e índices do catálogo | [#4](https://github.com/SPD-ES-2026-2/grupo7/issues/4) | [#9](https://github.com/SPD-ES-2026-2/grupo7/pull/9) | 02/12/2026 | P3 |
| P5 Serviços, controladores e erros da API | [#10](https://github.com/SPD-ES-2026-2/grupo7/issues/10) | [#12](https://github.com/SPD-ES-2026-2/grupo7/pull/12) | 02/12/2026 | P4 |
| P6 Testes da API | [#11](https://github.com/SPD-ES-2026-2/grupo7/issues/11) | [#12](https://github.com/SPD-ES-2026-2/grupo7/pull/12) | 02/12/2026 | P4 |
| P7 Seção 1.2 | [#13](https://github.com/SPD-ES-2026-2/grupo7/issues/13) | [#14](https://github.com/SPD-ES-2026-2/grupo7/pull/14) | 02/12/2026 | P0 |
| P8 Entidades JPA do desktop | [#15](https://github.com/SPD-ES-2026-2/grupo7/issues/15) | [#16](https://github.com/SPD-ES-2026-2/grupo7/pull/16) | 03/12/2026 | P2 |
| P9 Telas do desktop | [#17](https://github.com/SPD-ES-2026-2/grupo7/issues/17) | [#18](https://github.com/SPD-ES-2026-2/grupo7/pull/18) | 03/12/2026 | P8 |
| P10 Promoção e integrador | [#19](https://github.com/SPD-ES-2026-2/grupo7/issues/19) | [#20](https://github.com/SPD-ES-2026-2/grupo7/pull/20) | 04/12/2026 | P9 |
| P11 Seções 4, 5 e 6 | [#21](https://github.com/SPD-ES-2026-2/grupo7/issues/21) | [#22](https://github.com/SPD-ES-2026-2/grupo7/pull/22) | 04/12/2026 | P7 |
| P12 Relatório individual | [#23](https://github.com/SPD-ES-2026-2/grupo7/issues/23) | [#24](https://github.com/SPD-ES-2026-2/grupo7/pull/24) | 04/12/2026 | P11 |

Cada PR aponta para a branch da tarefa de que depende, para que o diff mostre só a tarefa. Até 04/12/2026, nenhum foi mesclado. A P5 e a P6 vieram no mesmo PR, porque os testes da API foram escritos antes do código.

## Resumo da entrega final

| Tarefa | Issue | Pull request | Aberto em | Base do PR | Situação em 11/12/2026 |
|---|---|---|---|---|---|
| F1 Rota Apache Camel | [#25](https://github.com/SPD-ES-2026-2/grupo7/issues/25) | [#26](https://github.com/SPD-ES-2026-2/grupo7/pull/26) | 11/12/2026 | `main` | Mesclado na `main` |
| F2 Idempotência | [#27](https://github.com/SPD-ES-2026-2/grupo7/issues/27) | [#28](https://github.com/SPD-ES-2026-2/grupo7/pull/28) | 11/12/2026 | F1 | Mesclado na branch da F1 |
| F3 Novas tentativas e fila de erros | [#29](https://github.com/SPD-ES-2026-2/grupo7/issues/29) | [#30](https://github.com/SPD-ES-2026-2/grupo7/pull/30) | 11/12/2026 | F2 | Mesclado na branch da F2 |
| F4 Reenvio das pendentes | [#31](https://github.com/SPD-ES-2026-2/grupo7/issues/31) | [#32](https://github.com/SPD-ES-2026-2/grupo7/pull/32) | 11/12/2026 | F3 | Mesclado na branch da F3 |
| F5 Retorno ao desktop | [#33](https://github.com/SPD-ES-2026-2/grupo7/issues/33) | [#34](https://github.com/SPD-ES-2026-2/grupo7/pull/34) | 11/12/2026 | F4 | Aberto |
| F6 Gerador Parquet | [#35](https://github.com/SPD-ES-2026-2/grupo7/issues/35) | [#36](https://github.com/SPD-ES-2026-2/grupo7/pull/36) | 11/12/2026 | F5 | Aberto |
| F7 Testes ponta a ponta | [#37](https://github.com/SPD-ES-2026-2/grupo7/issues/37) | [#38](https://github.com/SPD-ES-2026-2/grupo7/pull/38) | 11/12/2026 | F6 | Mesclado na branch da F6 |
| F8 CI, JaCoCo e `openapi.yaml` | [#39](https://github.com/SPD-ES-2026-2/grupo7/issues/39) | [#40](https://github.com/SPD-ES-2026-2/grupo7/pull/40) | 11/12/2026 | F7 | Mesclado na branch da F7 |
| F9 Demonstração | [#41](https://github.com/SPD-ES-2026-2/grupo7/issues/41) | [#42](https://github.com/SPD-ES-2026-2/grupo7/pull/42) | 11/12/2026 | F8 | Aberto |
| F10 Seções 4, 5 e 6, README e relatório | [#43](https://github.com/SPD-ES-2026-2/grupo7/issues/43) | [#44](https://github.com/SPD-ES-2026-2/grupo7/pull/44) | 11/12/2026 | F9 | Aberto |

Os PRs seguem a mesma pilha da entrega parcial: cada um aponta para a branch da tarefa anterior.

**O que está na `main`.** Só a F1 está na `main`. Os PRs da F2, da F3, da F4, da F7 e da F8 foram mesclados na branch que era a base de cada um, e não na `main`. A última branch da pilha, a da F10, contém todas as tarefas.

**Efeitos de mesclar na branch de base:**
- O "Closes" de um PR só fecha a issue quando ele é mesclado na branch padrão. Por isso as issues #27, #29, #31, #37 e #39 continuam abertas.
- O PR #36, da F6, mostra também a F7, que foi mesclada na branch dele.
- A correção do CI (`71e42a4`) entrou na branch da F8 depois do merge do #40. Ela chega à `main` junto com a F9.

## Contribuições

**02/12/2026 · [PR #5](https://github.com/SPD-ES-2026-2/grupo7/pull/5) · P1 · `f66a6bd`, `3b81ac7`, `d5b1a4f`**

- POM pai herdando do Spring Boot 4.1.3, que alinha as versões das dependências em todos os módulos, inclusive nos que não usam Spring. Módulos `comum`, `api`, `desktop` e `integrador`.
- `docker-compose.yml` com MongoDB 8.0 e Redis 7.4, com as portas presas ao `localhost`, e `.gitignore` para `target/`, arquivos de IDE e bancos SQLite.
- Testado com `mvn verify` na raiz e `docker compose up -d --wait`, que subiu os dois serviços saudáveis.
- Pendente: nada.

**02/12/2026 · [PR #6](https://github.com/SPD-ES-2026-2/grupo7/pull/6) · P0 e documentação inicial · `34c33b6`, `94fe9eb`, `12807ec`, `41017d8`**

- Seções 1.1 (introdução), 2 (objetivos, metas e entregas), 2.5 (tecnologias), 3 (divisão de tarefas e cronograma) e o rascunho da 4 (modelagem), com os diagramas UML em PlantUML e o modelo relacional e o ciclo de estágio em Mermaid.
- README com o resumo do projeto, como rodar e o índice da documentação.
- A permissão de escrita no repositório, a outra metade da P0, foi obtida.
- Pendente: o critério de aceite da P0 pede o PR mesclado na `main`.

**02/12/2026 · [PR #7](https://github.com/SPD-ES-2026-2/grupo7/pull/7) · P3 · `6e7f3e6`, `5300ce8`**

- `Estagio` com `podeIrPara`, seguindo o ciclo de estágios da seção 4.5.
- `EventoVersaoPromovida`, com os enums `TarefaML` e `PapelDataset`, e `EventosJson`, que converte o evento de e para JSON com datas em ISO-8601 e ignora campos desconhecidos.
- Testado com 26 testes no `comum`: as 16 combinações de transição, o destino nulo e a ida e volta do evento com o exemplo da seção 4.4.
- Pendente: nada.

**02/12/2026 · [PR #8](https://github.com/SPD-ES-2026-2/grupo7/pull/8) · P2 · `1d357d1`, `e19dd26`, `39b3232`**

- Resultado do teste de viabilidade: o Hibernate e o SQLite funcionam juntos, e não foi preciso trocar para o ORMLite.
- `schema.sql` com as chaves estrangeiras declaradas na própria tabela, Hibernate em modo `validate`, ids `Long` mapeados como `INTEGER` e `foreign_keys` ligado em cada conexão.
- Repositório de projetos que transforma nome repetido em mensagem, e uma janela JavaFX que cadastra e lista projetos.
- Testado com 10 testes em SQLite temporário e com o app aberto num banco novo, sem erro.
- Pendente: nada.

**02/12/2026 · [PR #9](https://github.com/SPD-ES-2026-2/grupo7/pull/9) · P4 · `3e0499b`, `b4fe943`, `1e04372`**

- Documentos e repositórios de modelos, versões e datasets.
- Numeração das versões com `findAndModify` e `$inc` em `modelos.ultimaVersao`.
- Índices únicos da seção 4.3 criados quando a API sobe, com o índice da origem parcial, para não barrar versões cadastradas sem origem.
- Testado com 11 testes no MongoDB do Compose e com os índices conferidos no `mongosh`.
- Pendente: nada.

**02/12/2026 · [PR #12](https://github.com/SPD-ES-2026-2/grupo7/pull/12) · P5 e P6 · `9da30b7` a `03fe490` (7 commits)**

- Serviços de modelos, versões e datasets. A criação de versão verifica a origem repetida e o dataset não cadastrado antes de gastar um número.
- Os endpoints da seção 4.7, com erros em `application/problem+json`: 400, 404, 409 e 422. Inclui a alteração simultânea barrada por `@Version` e as chaves com ponto em parâmetros e métricas.
- Swagger UI com título, descrição e as respostas de erro de cada endpoint.
- Testado com 93 testes, 26 no `comum` e 67 na `api`, e com `curl` em cada endpoint, com a API subida pelo jar.
- Pendente:
  - autenticação, fora do escopo da entrega parcial;
  - duas criações simultâneas com a mesma origem gastam um número de versão, embora o índice barre a segunda com 409;
  - as diferenças em relação à tabela da seção 4.7, corrigidas no texto na P11.

**02/12/2026 · [PR #14](https://github.com/SPD-ES-2026-2/grupo7/pull/14) · P7 · `d347bda`, `158e6b5`**

- Seção 1.2: gestão de modelos de aprendizado de máquina, registros de modelos e versionamento de dados, persistência poliglota e consistência entre bancos, e o posicionamento do trabalho.
- Cada afirmação sobre ferramenta foi conferida na documentação oficial, e a do ModelDB, no artigo.
- Pendente: nada.

**03/12/2026 · [PR #16](https://github.com/SPD-ES-2026-2/grupo7/pull/16) · P8 · `1920eed` a `b46452a` (6 commits, mais o merge da P3 em `76dd8e9`)**

- Entidades JPA que faltavam: `Execucao`, `Parametro`, `Metrica`, `Dataset`, `ExecucaoDataset`, `Promocao` e `Instalacao`, validadas pelo Hibernate contra o `schema.sql`.
- UUID da instalação gravado na primeira abertura do banco.
- Repositório genérico que traduz as violações do SQLite em exceções com mensagem clara, e espera por bloqueio em vez de falhar com `SQLITE_BUSY`.
- `dataset.num_linhas` passou de `INTEGER` para `BIGINT`.
- Testado com 61 testes, 26 no `comum` e 35 no `desktop`, e com a janela aberta num banco novo.
- Pendente: nada. A branch traz a P3 num commit de merge, porque usa o `PapelDataset`.

**03/12/2026 · [PR #18](https://github.com/SPD-ES-2026-2/grupo7/pull/18) · P9 · `a161954` a `4ff5d28` (8 commits)**

- Abas de projetos, experimentos, execuções e datasets, cada uma com listagem, cadastro, alteração e remoção.
- Execução gravada com parâmetros, métricas e datasets numa transação só.
- *Hash* SHA-256 do dataset calculado numa thread à parte ao escolher o arquivo. Mensagens que dizem qual dado repetiu.
- Testado com 100 testes, 26 no `comum` e 74 no `desktop`, e com um roteiro que abriu a janela real e acionou os botões.
- Pendente:
  - o status da execução continua texto livre no banco, e só a tela limita os três valores;
  - a escolha de arquivo pelo diálogo nativo e o Enter no botão padrão ficaram fora do roteiro.

**04/12/2026 · [PR #20](https://github.com/SPD-ES-2026-2/grupo7/pull/20) · P10 · `df1fecb` a `4aa17ad` (8 commits)**

- Botão **Promover…** na aba de execuções. O evento é gravado em `promocao` como `PENDENTE` antes da publicação no Redis e só passa a `ENVIADO` se algum assinante recebeu.
- Execução promovida não pode ser removida: a chave de `promocao` passou a `ON DELETE RESTRICT`.
- Integrador que assina `mlregistry.eventos` com o Lettuce e registra cada evento no log. Mensagem inválida vira aviso, sem derrubar a assinatura.
- `numLinhas` do evento aceita nulo.
- Testado com 127 testes (28 no `comum`, 91 no `desktop` e 8 no `integrador`) e com um roteiro na janela real em quatro cenários. Com o integrador ouvindo, a promoção ficou Enviada e o evento apareceu no log; com o integrador parado, o Redis fora do ar ou um servidor que não responde, ficou Pendente.
- Pendente:
  - um banco criado antes do PR mantém a cascata antiga;
  - um endereço malformado em `mlregistry.redis` derruba o integrador com *stack trace*;
  - o reenvio das pendentes (F4), a chamada à API (F1) e o retorno ao desktop (F5) ficam para a entrega final.

**04/12/2026 · [PR #22](https://github.com/SPD-ES-2026-2/grupo7/pull/22) · P11 · `4f9fac0`, `91f8ab5`, `aeb02fb`, `2b5978d`**

- Seção 4 revisada contra o código e com os `.svg` gerados de novo. Seções 5 (documentação do código e da API) e 6 (testes), novas.
- README com os comandos da API e do integrador.
- Conferido com `mvn clean verify` nas duas branches de código (67 testes na da API e 127 na da P10), com a API no ar para o Swagger e com uma revisão de cada afirmação contra o código.
- Pendente:
  - a API exige `numLinhas` no cadastro de dataset, e o evento aceita nulo. É preciso decidir antes da F1;
  - a meta de integridade relacional está coberta por um teste com a mesma regra em outra tabela, e não pelo exemplo exato da meta.

**04/12/2026 · [PR #24](https://github.com/SPD-ES-2026-2/grupo7/pull/24) · P12 · `fbc46ca`**

- Este relatório e o link no índice do README.

## Validação e pendências da entrega parcial

A entrega parcial está **pronta para revisão**: as tarefas P0 a P12 têm pull request aberto, e os testes passam. Somando as duas branches de código, são 194 testes: 28 no `comum`, 67 na `api`, 91 no `desktop` e 8 no `integrador`. O que cada um cobre está na seção 6.

Metas da seção 2.3 previstas para a entrega parcial:

- **Regras de estágio:** cumprida.
- **Integridade relacional:** cumprida com um teste equivalente, como descrito acima.
- **Promoção sem integrador:** cumprida, nos testes e no roteiro da P10.
- **Rastreabilidade dos dados, na parte do desktop:** cumprida.

O detalhe de cada meta está na seção 6.3.

Pendências:

- **Mesclar os pull requests.** Nenhum foi mesclado. A ordem dos números respeita as dependências: #5, #6, #7, #8, #9, #12, #14, #16, #18, #20, #22 e #24.
- **`numLinhas` nulo e a API**, a decidir antes da F1.
- **Alterar uma execução já promovida** continua permitido. O evento guardado não muda, e a regra fica para decidir na entrega final.
- **Detalhes conhecidos:** o endereço malformado do Redis no integrador e a cascata antiga em bancos de desenvolvimento.
- **Entrega final:** as tarefas F1 a F10 da seção 3.4.

## Contribuições da entrega final

**11/12/2026 · [PR #26](https://github.com/SPD-ES-2026-2/grupo7/pull/26) · F1 · `09a41c3` a `7e0c2b6` (4 commits)**

- Rota Apache Camel no integrador:
  - confere o evento;
  - garante cada dataset pelo *hash* e o modelo pelo nome;
  - cria a versão com a origem.
- Cliente HTTP da API, com o cliente do JDK e esperas de 2 s para conectar e 5 s para responder.
- `numLinhas` opcional na API, a decisão que a P11 tinha deixado em aberto.
- A promoção passou a recusar execução sem artefato, que a API recusaria.
- Testado com 210 testes (28 no `comum`, 68 na `api`, 92 no `desktop` e 22 no `integrador`) e com um ensaio com a API e o integrador no ar.
  - O evento publicado pelo `redis-cli` virou a versão 1, com o dataset sem número de linhas.
  - Reenviar o mesmo evento deu 409, o caso que a F2 trata.
- Pendente: nada.

**11/12/2026 · [PR #28](https://github.com/SPD-ES-2026-2/grupo7/pull/28) · F2 · `18d50da`**

- O 409 da origem repetida vira evento já processado: o integrador registra "já processado" como informação, sem linha de erro.
- Testado com 24 testes no `integrador` e com o mesmo evento publicado três vezes. O catálogo ficou com uma versão só, e o log mostra um "registrado" e dois "já processado".
- Pendente: nada.

**11/12/2026 · [PR #30](https://github.com/SPD-ES-2026-2/grupo7/pull/30) · F3 · `1dec574`, `ec397dd`, `f105c51`**

- Novas tentativas para API fora do ar, sem resposta ou com 5xx: 3, com esperas de 1, 2 e 4 s.
- Fila de erros `mlregistry.dlq`, numa lista do Redis. Cada entrada guarda a mensagem original, o erro e o número de tentativas. Os 4xx vão direto para ela.
- Comando `reprocessar`, que passa de novo pela rota os eventos da fila.
- A mensagem de um erro de validação traz os campos inválidos.
- Testado com 37 testes no `integrador`, com a fila num Redis em Testcontainers, e com um ensaio:
  - **API parada:** três novas tentativas, 1, 2 e 4 s depois de cada falha, e o evento na fila com 4 tentativas;
  - **dataset sem nome:** foi direto para a fila;
  - **reprocessamento:** registrou o primeiro evento, e o segundo, com o mesmo 400, voltou para a fila.
- Pendente: nada.

**11/12/2026 · [PR #32](https://github.com/SPD-ES-2026-2/grupo7/pull/32) · F4 · `ba34b1b`, `d7a0baa`**

- O desktop reenvia as promoções pendentes ao abrir e pelo botão **Reenviar pendentes**:
  - da mais antiga para a mais nova;
  - com o JSON guardado, e portanto com o mesmo `eventoId`;
  - parando na primeira que não tiver assinante.
- Testado com 99 testes no `desktop` e com um ensaio que chamou as classes do desktop sem a tela.
  - Com o integrador parado, duas promoções ficaram pendentes.
  - Com ele de volta, "2 de 2 promoções pendentes reenviadas.", e as versões saíram com os `eventoId` gravados.
- Pendente: o roteiro clicado pela tela, feito na F9.

**11/12/2026 · [PR #34](https://github.com/SPD-ES-2026-2/grupo7/pull/34) · F5 · `78bf712` a `a6adaf2` (7 commits)**

- `GET /versoes?instalacaoId=&execucaoId=` na API.
- Evento `VersaoRegistrada` no `comum`. O integrador o publica em `mlregistry.retorno`, também no evento repetido.
- O desktop assina o retorno, grava a versão e o estágio na promoção e mostra o estágio na coluna **Promoção**. Ao abrir, sincroniza as promoções pela API.
- A revisão de segurança apontou que uma mensagem forjada no canal poderia mudar uma promoção. Agora o retorno só vale se o `eventoId` bater com o da promoção gravada.
- Testado com 33 testes no `comum`, 74 na `api`, 43 no `integrador` e 115 no `desktop`, e com um ensaio sem a tela:
  - o retorno chegou pelo canal;
  - o estágio `STAGING` chegou pela sincronização;
  - com a API parada, a sincronização avisou que ela não respondeu.
- Pendente: o canal do Redis não tem autenticação, como o resto do sistema (fora do escopo, seção 2.2).

**11/12/2026 · [PR #36](https://github.com/SPD-ES-2026-2/grupo7/pull/36) · F6 · `63c7cb6`, `19cd729`, `a6c59a2`**

- Gerador em Python 3.11, com o `uv`: clientes, produtos, pedidos e itens de pedido a partir de uma semente.
- Parquet com Snappy e esquema fixo, e o manifesto com o número de linhas e o SHA-256 de cada arquivo.
- Testado com 14 testes do pytest. A execução com os padrões levou 2,2 s e gerou 10.000 clientes, 500 produtos, 50.000 pedidos e 149.640 itens.
- Pendente: nada.

**11/12/2026 · [PR #38](https://github.com/SPD-ES-2026-2/grupo7/pull/38) · F7 · `bf36ecf`, `cd2cb01`**

- Módulo `e2e`: a API, o integrador e o desktop sem a tela, com o Redis e o MongoDB em Testcontainers, em 5 cenários (seção 6.2).
- O jar executável da API ganhou o classificador `exec`, para o jar comum servir de dependência ao `e2e`.
- Testado com os 5 testes, cerca de 19 s, três vezes seguidas sem falha.
- Pendente: nada.

**11/12/2026 · [PR #40](https://github.com/SPD-ES-2026-2/grupo7/pull/40) · F8 · `c5c1f4b` a `44c3e8c` (4 commits), e `71e42a4`**

- JaCoCo em todos os módulos, com o relatório agregado no `e2e`.
- Contrato da API com o servidor local, respostas em JSON e erros em `problem+json`.
- `docs/openapi.yaml` conferido pelo `OpenApiTest`.
- GitHub Actions com um job Java e outro do gerador.
- Testado com 271 testes Java, com `mvn clean verify`.
  - A primeira execução do CI falhou no job do gerador, porque a ação `setup-uv` não publica a tag `v10`.
  - O `71e42a4` fixou a `v10.4.2`, e o CI do PR #42, que já traz a correção, passou nos dois jobs.
- Pendente: nada.

**11/12/2026 · [PR #42](https://github.com/SPD-ES-2026-2/grupo7/pull/42) · F9 · `f247b3d`**

- Roteiro da demonstração em nove passos, em `docs/07-demonstracao.md`, e o registro do ensaio.
- O ensaio usou a janela real do desktop, a API, o integrador, o gerador, o Redis e o MongoDB, e todos os passos deram o esperado:
  - cadastro;
  - promoção;
  - catálogo, com um 422;
  - sincronização;
  - integrador parado;
  - evento repetido;
  - API fora do ar, com novas tentativas, fila de erros e reprocessamento.
- Pendente: na largura padrão da janela, a coluna **Promoção** fica fora da área visível. O roteiro pede para maximizar a janela.

**11/12/2026 · [PR #44](https://github.com/SPD-ES-2026-2/grupo7/pull/44) · F10 · `84fa6dc` a `05c784b` (5 commits), e este relatório**

- Seções 4, 5 e 6 descrevendo a entrega final:
  - diagramas de componentes e de sequência refeitos;
  - seção 4.8, sobre os dados do gerador;
  - seção 5.5, sobre o CI e a cobertura;
  - a cobertura e as metas na seção 6.
- Seção 2.5 com as versões das dependências novas, e o README.
- O teste da métrica de execução inexistente, o exemplo exato da meta de integridade relacional.
- Testado com `mvn clean verify` (272 testes Java) e `uv run pytest` (14). Cada afirmação nova foi conferida contra o código.
- Pendente: nada.

## Validação e pendências da entrega final

A entrega final está **pronta para revisão**. As tarefas F1 a F10 têm pull request, e os 286 testes passam: 272 Java e 14 do gerador. O CI do PR #42 passou nos dois jobs.

Cobertura do relatório agregado: 62,2% das linhas e 50,9% dos ramos. Sem as telas do desktop e o `IntegradorApp`, que só rodam como interface ou processo, os módulos ficam entre 95% e 98% das linhas (seção 6.3).

As oito metas da seção 2.3 estão cobertas por testes, como mostra a seção 6.4. A meta de integridade relacional passou a ser coberta pelo exemplo exato.

Pendências:

- **Levar a pilha para a `main`.** Só a F1 está lá, como descrito no resumo acima. As issues #27, #29, #31, #37 e #39 continuam abertas pelo mesmo motivo.
- **Alterar uma execução já promovida** continua permitido. O evento guardado não muda.
- **Coluna Promoção:** fica fora da área visível na largura padrão da janela, como achado no ensaio da F9.
- **`IntegradorApp`** não tem teste próprio. Um endereço malformado em `mlregistry.redis` ainda derruba o integrador com *stack trace*.
- **Detalhes conhecidos da entrega parcial:**
  - duas criações simultâneas com a mesma origem gastam um número de versão;
  - bancos de desenvolvimento criados antes da P10 mantêm a cascata antiga.
