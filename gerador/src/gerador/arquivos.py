"""Gravação dos arquivos Parquet e do manifesto com o número de linhas e o hash de cada um."""

from __future__ import annotations

import hashlib
import json
from dataclasses import dataclass
from importlib.metadata import version
from pathlib import Path

import pandas as pd
import pyarrow as pa
import pyarrow.parquet as pq

NOME_DO_MANIFESTO = "manifesto.json"
COMPRESSAO = "snappy"

ESQUEMAS = {
    "clientes": pa.schema(
        [
            ("cliente_id", pa.int64()),
            ("nome", pa.string()),
            ("uf", pa.string()),
            ("segmento", pa.string()),
            ("cadastrado_em", pa.date32()),
        ]
    ),
    "produtos": pa.schema(
        [
            ("produto_id", pa.int64()),
            ("nome", pa.string()),
            ("categoria", pa.string()),
            ("preco_base", pa.float64()),
            ("custo", pa.float64()),
        ]
    ),
    "pedidos": pa.schema(
        [
            ("pedido_id", pa.int64()),
            ("cliente_id", pa.int64()),
            ("data_pedido", pa.date32()),
            ("status_pagamento", pa.string()),
            ("total", pa.float64()),
        ]
    ),
    "itens_pedido": pa.schema(
        [
            ("pedido_id", pa.int64()),
            ("produto_id", pa.int64()),
            ("quantidade", pa.int64()),
            ("preco_unitario", pa.float64()),
            ("total_item", pa.float64()),
        ]
    ),
}


@dataclass(frozen=True)
class DatasetGerado:
    """Uma entrada do manifesto, com os nomes de campo do catálogo."""

    nome: str
    versao: str
    caminho: str
    num_linhas: int
    hash_sha256: str

    def para_json(self) -> dict[str, object]:
        return {
            "nome": self.nome,
            "versao": self.versao,
            "caminho": self.caminho,
            "numLinhas": self.num_linhas,
            "hashSha256": self.hash_sha256,
        }


def nome_do_arquivo(nome: str, versao: str) -> str:
    """clientes e 2.1 viram clientes_v2_1.parquet, como no exemplo da seção 4.4."""
    return f"{nome}_v{versao.replace('.', '_')}.parquet"


def gravar(
    tabelas: dict[str, pd.DataFrame], saida: Path, versao: str, parametros: dict[str, int]
) -> list[DatasetGerado]:
    """Grava um Parquet por tabela e o manifesto, nessa ordem, na pasta de saída."""
    saida.mkdir(parents=True, exist_ok=True)
    gerados = [_gravar_tabela(nome, tabela, saida, versao) for nome, tabela in tabelas.items()]
    manifesto = {
        "gerador": f"mlregistry-gerador {version('mlregistry-gerador')}",
        "parametros": parametros,
        "datasets": [gerado.para_json() for gerado in gerados],
    }
    (saida / NOME_DO_MANIFESTO).write_text(
        json.dumps(manifesto, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
    )
    return gerados


def sha256(caminho: Path) -> str:
    resumo = hashlib.sha256()
    with caminho.open("rb") as arquivo:
        for bloco in iter(lambda: arquivo.read(1 << 20), b""):
            resumo.update(bloco)
    return resumo.hexdigest()


def _gravar_tabela(nome: str, tabela: pd.DataFrame, saida: Path, versao: str) -> DatasetGerado:
    caminho = saida / nome_do_arquivo(nome, versao)
    arrow = pa.Table.from_pandas(tabela, schema=ESQUEMAS[nome], preserve_index=False)
    pq.write_table(arrow, caminho, compression=COMPRESSAO)
    return DatasetGerado(nome, versao, caminho.name, arrow.num_rows, sha256(caminho))
