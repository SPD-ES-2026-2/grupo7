# 7. Demonstração

Roteiro da apresentação da entrega final. O roteiro segue o caminho de uma execução de treino:

1. arquivo Parquet
2. cadastro no desktop
3. evento no Redis
4. integrador
5. catálogo
6. de volta ao desktop

Em cada passo, mostra uma das metas da seção 2.3. As falhas entram depois que o caminho feliz está na tela: integrador parado, evento repetido e API fora do ar.

| Passo | Meta da seção 2.3 |
|---|---|
| 2 | Rastreabilidade dos dados |
| 3 e 4 | Sincronização |
| 4 | Regras de estágio |
| 5 | Sincronização (estágio de volta ao desktop) |
| 6 | Promoção sem integrador e reenvio |
| 7 | Idempotência |
| 8 | Tratamento de falhas |

A seção 7.3 registra o ensaio, com o resultado de cada passo, e a seção 7.4 traz o vídeo da demonstração.

## 7.1 Preparação

Antes da apresentação, com Java 21, Maven, Docker e `uv` instalados:

```bash
docker compose up -d
mvn -q install -DskipTests
docker compose exec -T mongodb mongosh --quiet mlregistry --eval 'db.dropDatabase()'
docker compose exec -T redis redis-cli DEL mlregistry.dlq
(cd gerador && uv run gerador)
```

O `dropDatabase` e o `DEL` começam a demonstração com o catálogo e a fila de erros vazios.

Cada processo roda num terminal próprio, que fica visível. Um quarto terminal fica livre para os comandos da apresentação.

| Terminal | Comando |
|---|---|
| API | `mvn -pl api spring-boot:run` |
| Integrador | `mvn -pl integrador exec:java` |
| Desktop | `mvn -pl desktop javafx:run -Dmlregistry.db=/tmp/mlregistry-demo.db` |

O banco do desktop num arquivo novo começa sem histórico. Maximize a janela do desktop: na largura padrão, a coluna **Promoção** da aba Execuções só aparece rolando a tabela para a direita.

## 7.2 Roteiro

### Passo 1. Os dados

Abrir `gerador/data/manifesto.json`. Mostrar:
- os quatro arquivos;
- o número de linhas e o SHA-256 de cada um;
- os parâmetros usados.

A mesma semente gera os mesmos arquivos, com o mesmo hash.

### Passo 2. Cadastro no desktop

1. **Aba Datasets.**
   - Cadastrar `clientes`, versão 1.0. Em **Escolher arquivo...**, escolher `gerador/data/clientes_v1_0.parquet`.
   - O hash calculado pelo desktop é o mesmo do manifesto.
   - O número de linhas vem do manifesto.
   - Repetir com `pedidos`.
2. **Aba Projetos.** Criar o projeto `churn`.
3. **Aba Experimentos.** Criar o experimento `baseline`.
4. **Aba Execuções.** Criar uma execução `xgboost`:
   - status Concluída;
   - artefato `artefatos/churn-classifier/xgboost.joblib`;
   - parâmetros `max_depth` = 6 e `learning_rate` = 0.1;
   - métricas `auc` = 0,91 e `f1` = 0,84;
   - `clientes` como treino e `pedidos` como validação.

### Passo 3. Promoção

1. Selecionar a execução 1 e clicar em **Promover…**.
2. Na janela, informar o modelo `churn-classifier`, com a tarefa Classificação.
3. Na tela do desktop, mostrar:
   - a mensagem "Execução nº 1 promovida. O evento chegou a 1 assinante.";
   - a coluna Promoção passando para "No catálogo (sem estágio)".
4. No terminal do integrador, mostrar as linhas na ordem:
   - evento recebido;
   - datasets e modelo cadastrados;
   - "virou a versão 1";
   - retorno publicado.

### Passo 4. O catálogo no Swagger UI

Em <http://localhost:8080/swagger-ui.html>:

1. `GET /modelos`: o `churn-classifier`, com a tarefa.
2. `GET /modelos/{modeloId}/versoes`: a versão 1, com:
   - a origem (instalação, execução e `eventoId`);
   - as métricas, os parâmetros e os dois datasets.
3. `GET /datasets?hashSha256=<hash do clientes no manifesto>`: o mesmo arquivo, agora no catálogo.
4. `PATCH /versoes/{id}/estagio`:
   - `{"estagio": "STAGING"}` responde 200.
   - `{"estagio": "NENHUM"}` responde 422 em `application/problem+json`, com os destinos permitidos a partir de STAGING.
   - `{"estagio": "PRODUCTION"}` responde 200.

### Passo 5. Sincronização ao abrir

1. Fechar o desktop e abrir de novo, com o mesmo comando.
2. A mensagem da aba Execuções diz "1 promoção atualizada com o catálogo.".
3. A coluna mostra "No catálogo (Production)": o estágio mudou na API, com o desktop fechado, e chegou pela sincronização. O botão **Reenviar pendentes** faz a mesma sincronização com o desktop aberto.

### Passo 6. Integrador parado

1. Parar o integrador com Ctrl+C.
2. Criar a execução `lightgbm`, igual à primeira, e promover. O desktop avisa "nenhum integrador recebeu o evento. A promoção ficou pendente.", e a coluna mostra "Pendente".
3. Subir o integrador de novo e clicar em **Reenviar pendentes**.
4. Resultado:
   - O desktop diz "1 de 1 promoção pendente reenviada.".
   - A coluna passa para "No catálogo (sem estágio)".
   - A versão 2 tem na origem o mesmo `eventoId` que o desktop gravou na promoção.

### Passo 7. Evento repetido

Publicar de novo, à mão, o evento guardado da execução 2:

```bash
docker compose exec -T redis redis-cli PUBLISH mlregistry.eventos \
  "$(sqlite3 /tmp/mlregistry-demo.db 'select evento_json from promocao where execucao_id = 2')"
```

No terminal do integrador, aparece "já processado: … Nada foi criado.". `GET /modelos/{modeloId}/versoes` continua com duas versões.

### Passo 8. API fora do ar

1. Parar a API com Ctrl+C.
2. Criar a execução `catboost` e promover. A coluna fica "Enviada": o integrador recebeu o evento, mas a API não responde.
3. No terminal do integrador:
   - três novas tentativas, com 1, 2 e 4 s de espera;
   - "foi para a fila de erros depois de 4 tentativa(s)".
4. Ver a mensagem na fila de erros:
   ```bash
   docker compose exec -T redis redis-cli LINDEX mlregistry.dlq -1
   ```
5. Subir a API de novo e reprocessar a fila:
   ```bash
   mvn -q -pl integrador exec:java -Dexec.args=reprocessar
   ```
6. Resultado:
   - O comando termina com "Restam 0 na fila".
   - O retorno chega ao desktop aberto, e a coluna da execução 3 passa para "No catálogo (sem estágio)".

### Passo 9. Fechamento

Mostrar:
- a última execução do workflow de CI no GitHub, com o relatório de cobertura;
- o `docs/openapi.yaml` exportado;
- os testes ponta a ponta (`mvn -pl e2e test`), que repetem sem a tela a promoção, a sincronização, o reenvio, o evento repetido e a fila de erros.

## 7.3 Ensaio de 11/12/2026

O ensaio seguiu o roteiro com Docker, a API, o integrador, o gerador e a janela real do desktop.

**Como foi conduzido**
- **Desktop:** os passos foram acionados por um programa descartável que abre o `MLRegistryApp`, preenche os campos e aciona os botões pelo JavaFX, como na seção 6.5. Só a escolha do arquivo, que usa o seletor nativo do sistema, foi trocada pela chamada direta ao cálculo do hash.
- **API e Redis:** os passos usaram os comandos acima, com `curl` no lugar do Swagger UI.
- **Catálogo:** foi um banco separado, `mlregistry_ensaio_f9`, para não misturar com outros dados.

| Passo | Resultado |
|---|---|
| 1. Dados | O gerador gravou os quatro arquivos e o manifesto em cerca de 2 s. O hash do `clientes_v1_0.parquet` foi o mesmo do teste do gerador. |
| 2. Cadastro | O hash calculado pelo desktop bateu com o do manifesto nos dois datasets. Projeto, experimento e execução foram salvos. |
| 3. Promoção | "Execução nº 1 promovida. O evento chegou a 1 assinante.", e depois "No catálogo (sem estágio)". O integrador cadastrou os dois datasets e o modelo e registrou a versão 1. |
| 4. Catálogo | `GET /modelos` trouxe o `churn-classifier` com a tarefa CLASSIFICACAO. A versão 1 trouxe a origem e os dois datasets com os hashes do manifesto. `GET /datasets?hashSha256=` achou o `clientes` com 10.000 linhas. STAGING deu 200. NENHUM deu 422: "Não é possível passar de STAGING para NENHUM. A partir de STAGING, os destinos permitidos são: PRODUCTION, ARCHIVED.". PRODUCTION deu 200. |
| 5. Sincronização | Ao abrir: "1 promoção atualizada com o catálogo.", e a execução 1 ficou "No catálogo (Production)". |
| 6. Integrador parado | "Execução nº 2 promovida, mas nenhum integrador recebeu o evento. A promoção ficou pendente." Com o integrador de volta, o desktop reenviou a pendente ao abrir ("1 de 1 promoção pendente reenviada."). A execução 2 virou a versão 2, com o `eventoId` gravado na promoção. |
| 7. Evento repetido | O `PUBLISH` chegou a 1 assinante. O integrador registrou "já processado … Nada foi criado.", e a instalação continuou com as versões 1 e 2. |
| 8. API fora do ar | Evento recebido às 22:47:20,117. Novas tentativas às 21,158, 23,169 e 27,180 (esperas de 1, 2 e 4 s). Fila de erros às 27,205, com 4 tentativas e o erro "a API em http://localhost:8080 não respondeu". O reprocessamento, com a API de volta, registrou a versão 3, publicou o retorno e terminou com "Restam 0 na fila". |

**Duas diferenças em relação à apresentação**
- **Passo 8:** o desktop estava fechado durante o reprocessamento. A execução 3 chegou a "No catálogo (sem estágio)" pela sincronização ao abrir ("1 promoção atualizada com o catálogo."), não pelo canal de retorno. O caminho pelo canal, com o desktop aberto, foi ensaiado na PR da F5.
- **Passo 6:** o reenvio aconteceu ao abrir o desktop, e não pelo botão **Reenviar pendentes**. Os dois chamam o mesmo serviço.

**Ajuste no roteiro:** na largura padrão da janela, a coluna Promoção fica fora da área visível. Por isso a seção 7.1 pede para maximizar a janela.

## 7.4 Vídeo da demonstração

O arquivo [`docs/video/demonstracao.mp4`](video/demonstracao.mp4) mostra os nove passos da seção 7.2. Foi gravado em 12/12/2026, tem 3 min 54 s e está em 1920x1080.

**O que aparece na tela**
- À esquerda, a janela real do desktop.
- À direita, o terminal, com os comandos e as respostas da API, e o log do integrador.
- No alto, o passo e o que ele mostra. Embaixo, o estado do Redis, do MongoDB, da API, do integrador e do desktop.

**Como foi gravado**
- Os passos foram acionados por um programa do mesmo tipo do usado no ensaio (seção 7.3), que preenche os campos e aciona os botões pelo JavaFX. Cada quadro é uma captura da janela, e o ffmpeg juntou os quadros no MP4.
- A API, o integrador, o gerador e o `redis-cli` rodaram de verdade, com um catálogo separado, `mlregistry_video`. O terminal e o log mostram a saída real deles.

**Diferenças em relação à apresentação**
- **Escolha do arquivo:** o seletor nativo não aparece. Um aviso mostra o arquivo escolhido, e o hash é calculado pelo próprio código do desktop. O caminho foi passado relativo ao repositório (`gerador/data/...`), e não absoluto.
- **Passo 4:** as requisições aparecem no terminal, no lugar do Swagger UI. Ids e hashes vêm abreviados, menos o `eventoId` do passo 6, que aparece inteiro para comparar com o do SQLite.
- **Passo 9:** a última execução do CI aparece pelo `gh run list`, e os testes ponta a ponta e o `docs/openapi.yaml` aparecem pelo `ls`. Os testes não rodam no vídeo.
- **Janela:** a janela foi aumentada, e a divisória e as larguras das colunas da tela de Execuções foram ajustadas, para a coluna Promoção caber inteira.
- **Tempo:** a espera da API subindo de novo, no passo 8, foi cortada.

As duas diferenças do ensaio não se repetem no vídeo. No passo 6, o reenvio é pelo botão **Reenviar pendentes**. No passo 8, o desktop fica aberto e recebe o retorno pelo canal.
