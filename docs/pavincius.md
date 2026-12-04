# Relatório de PAVincius

**Papel no projeto** — Único integrante do grupo 7 (seção 3.1 de [docs/03-divisao-de-tarefas.md](03-divisao-de-tarefas.md)). Responsável por todos os módulos (`comum`, `api`, `desktop` e `integrador`), pela documentação e pelo fluxo de issues, branches e pull requests. No GitHub e nos commits, aparece como `PAVincius`.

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

## Validação e pendências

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
