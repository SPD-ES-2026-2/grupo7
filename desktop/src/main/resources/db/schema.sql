-- Esquema do histórico de experimentos (seção 4.2 do relatório).
-- As chaves estrangeiras ficam declaradas na própria tabela porque o SQLite não acrescenta
-- restrições com ALTER TABLE. INTEGER PRIMARY KEY AUTOINCREMENT impede que um id apagado
-- seja reaproveitado. As datas são texto ISO-8601. O Hibernate só valida este esquema.
-- O BancoSqlite separa os comandos em cada ponto e vírgula: não use esse sinal em comentários.

CREATE TABLE IF NOT EXISTS instalacao (
    id        TEXT PRIMARY KEY,
    criada_em TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS projeto (
    id        INTEGER PRIMARY KEY AUTOINCREMENT,
    nome      TEXT    NOT NULL UNIQUE,
    descricao TEXT,
    criado_em TEXT    NOT NULL
);

CREATE TABLE IF NOT EXISTS experimento (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    projeto_id INTEGER NOT NULL REFERENCES projeto (id) ON DELETE CASCADE,
    nome       TEXT    NOT NULL,
    descricao  TEXT,
    UNIQUE (projeto_id, nome)
);

CREATE TABLE IF NOT EXISTS execucao (
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    experimento_id INTEGER NOT NULL REFERENCES experimento (id) ON DELETE CASCADE,
    algoritmo      TEXT    NOT NULL,
    status         TEXT    NOT NULL,
    inicio         TEXT,
    fim            TEXT,
    artefato_uri   TEXT
);

CREATE TABLE IF NOT EXISTS parametro (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    execucao_id INTEGER NOT NULL REFERENCES execucao (id) ON DELETE CASCADE,
    chave       TEXT    NOT NULL,
    valor       TEXT    NOT NULL,
    UNIQUE (execucao_id, chave)
);

CREATE TABLE IF NOT EXISTS metrica (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    execucao_id INTEGER NOT NULL REFERENCES execucao (id) ON DELETE CASCADE,
    chave       TEXT    NOT NULL,
    valor       REAL    NOT NULL,
    UNIQUE (execucao_id, chave)
);

CREATE TABLE IF NOT EXISTS dataset (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    nome        TEXT    NOT NULL,
    versao      TEXT    NOT NULL,
    caminho     TEXT    NOT NULL,
    -- BIGINT tem afinidade INTEGER (64 bits) e é o tipo que o Hibernate espera para um Long
    num_linhas  BIGINT,
    hash_sha256 TEXT    NOT NULL UNIQUE,
    UNIQUE (nome, versao)
);

-- Um dataset usado por alguma execução não pode ser apagado (RESTRICT): apagar o vínculo
-- sem aviso faria a execução perder a referência aos dados com que foi treinada.
CREATE TABLE IF NOT EXISTS execucao_dataset (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    execucao_id INTEGER NOT NULL REFERENCES execucao (id) ON DELETE CASCADE,
    dataset_id  INTEGER NOT NULL REFERENCES dataset (id) ON DELETE RESTRICT,
    papel       TEXT    NOT NULL CHECK (papel IN ('TREINO', 'VALIDACAO', 'TESTE')),
    UNIQUE (execucao_id, dataset_id, papel)
);

-- Uma execução promovida não pode ser apagada (RESTRICT), nem pela cascata do experimento ou do
-- projeto: ela é a origem de uma versão no catálogo, e o evento guardado aqui serve para o reenvio.
CREATE TABLE IF NOT EXISTS promocao (
    id                 INTEGER PRIMARY KEY AUTOINCREMENT,
    execucao_id        INTEGER NOT NULL UNIQUE REFERENCES execucao (id) ON DELETE RESTRICT,
    evento_id          TEXT    NOT NULL UNIQUE,
    evento_json        TEXT    NOT NULL,
    status             TEXT    NOT NULL CHECK (status IN ('PENDENTE', 'ENVIADO')),
    versao_id_catalogo TEXT,
    estagio_catalogo   TEXT,
    criada_em          TEXT    NOT NULL
);
