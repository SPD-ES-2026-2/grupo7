"""Geração dos dados sintéticos de e-commerce: clientes, produtos, pedidos e itens de pedido.

O modelo segue o tutorial da KDnuggets citado em docs/02-tecnologias-e-ferramentas.md: cada
pedido é de um cliente existente, cada item é de um pedido e de um produto existentes, e o
total do pedido é a soma dos itens. Tudo sai de uma semente, sem depender da data de hoje, para
que a mesma semente gere os mesmos arquivos, com o mesmo hash.
"""

from __future__ import annotations

from dataclasses import dataclass
from datetime import date

import numpy as np
import pandas as pd
from faker import Faker

SEGMENTOS = ("basico", "padrao", "premium")
PESOS_DOS_SEGMENTOS = (0.29, 0.51, 0.20)

# Faixa do preço base, em reais, de cada categoria.
CATEGORIAS = {
    "Eletrônicos": (300.0, 4000.0),
    "Automotivo": (50.0, 800.0),
    "Esportes": (40.0, 600.0),
    "Vestuário": (30.0, 300.0),
    "Livros": (20.0, 120.0),
}
CUSTO_SOBRE_PRECO = (0.40, 0.75)
VARIACAO_DO_PRECO_NO_PEDIDO = (0.90, 1.10)

STATUS_DE_PAGAMENTO = ("concluido", "pendente", "falhou")
PESOS_DOS_STATUS = (0.90, 0.05, 0.05)

INICIO_DOS_CADASTROS = date(2023, 1, 1)
FIM_DOS_CADASTROS = date(2025, 6, 30)
INICIO_DOS_PEDIDOS = date(2025, 1, 1)
FIM_DOS_PEDIDOS = date(2025, 12, 31)

MAX_ITENS_POR_PEDIDO = 5
MAX_QUANTIDADE_POR_ITEM = 5


@dataclass(frozen=True)
class Tamanhos:
    """Quantos clientes, produtos e pedidos gerar. Os itens dependem dos pedidos."""

    clientes: int
    produtos: int
    pedidos: int


@dataclass(frozen=True)
class Tabelas:
    clientes: pd.DataFrame
    produtos: pd.DataFrame
    pedidos: pd.DataFrame
    itens_pedido: pd.DataFrame

    def por_nome(self) -> dict[str, pd.DataFrame]:
        return {
            "clientes": self.clientes,
            "produtos": self.produtos,
            "pedidos": self.pedidos,
            "itens_pedido": self.itens_pedido,
        }


def gerar(tamanhos: Tamanhos, semente: int) -> Tabelas:
    rng = np.random.default_rng(semente)
    fake = Faker("pt_BR")
    fake.seed_instance(semente)
    clientes = _clientes(rng, fake, tamanhos.clientes)
    produtos = _produtos(rng, tamanhos.produtos)
    pedidos, itens = _pedidos_e_itens(rng, clientes, produtos, tamanhos.pedidos)
    return Tabelas(clientes, produtos, pedidos, itens)


def _clientes(rng: np.random.Generator, fake: Faker, n: int) -> pd.DataFrame:
    return pd.DataFrame(
        {
            "cliente_id": np.arange(1, n + 1, dtype=np.int64),
            "nome": [fake.name() for _ in range(n)],
            "uf": [fake.estado_sigla() for _ in range(n)],
            "segmento": rng.choice(SEGMENTOS, size=n, p=PESOS_DOS_SEGMENTOS).tolist(),
            "cadastrado_em": _datas(rng, np.datetime64(INICIO_DOS_CADASTROS), FIM_DOS_CADASTROS, n),
        }
    )


def _produtos(rng: np.random.Generator, n: int) -> pd.DataFrame:
    nomes = list(CATEGORIAS)
    faixas = np.array([CATEGORIAS[nome] for nome in nomes])
    categoria = rng.integers(0, len(nomes), n)
    minimo, maximo = faixas[categoria, 0], faixas[categoria, 1]
    preco = np.round(minimo + rng.random(n) * (maximo - minimo), 2)
    custo = np.round(preco * rng.uniform(*CUSTO_SOBRE_PRECO, n), 2)
    ids = np.arange(1, n + 1, dtype=np.int64)
    return pd.DataFrame(
        {
            "produto_id": ids,
            "nome": [f"{nomes[c]} {i}" for c, i in zip(categoria, ids)],
            "categoria": [nomes[c] for c in categoria],
            "preco_base": preco,
            "custo": custo,
        }
    )


def _pedidos_e_itens(
    rng: np.random.Generator, clientes: pd.DataFrame, produtos: pd.DataFrame, n: int
) -> tuple[pd.DataFrame, pd.DataFrame]:
    pedido_id = np.arange(1, n + 1, dtype=np.int64)
    cliente = rng.integers(0, len(clientes), n)
    cadastro = np.array(clientes["cadastrado_em"].tolist(), dtype="datetime64[D]")[cliente]
    # Um cliente só compra depois de se cadastrar.
    piso = np.maximum(cadastro, np.datetime64(INICIO_DOS_PEDIDOS))
    data_pedido = _datas(rng, piso, FIM_DOS_PEDIDOS, n)
    status = rng.choice(STATUS_DE_PAGAMENTO, size=n, p=PESOS_DOS_STATUS).tolist()

    itens = _itens(rng, pedido_id, produtos)
    totais = itens.groupby("pedido_id")["total_item"].sum().round(2)
    pedidos = pd.DataFrame(
        {
            "pedido_id": pedido_id,
            "cliente_id": clientes["cliente_id"].to_numpy()[cliente],
            "data_pedido": data_pedido,
            "status_pagamento": status,
            "total": totais.reindex(pedido_id).to_numpy(),
        }
    )
    return pedidos, itens


def _itens(rng: np.random.Generator, pedido_id: np.ndarray, produtos: pd.DataFrame) -> pd.DataFrame:
    por_pedido = rng.integers(1, MAX_ITENS_POR_PEDIDO + 1, len(pedido_id))
    item_do_pedido = np.repeat(pedido_id, por_pedido)
    m = len(item_do_pedido)
    produto = rng.integers(0, len(produtos), m)
    preco = np.round(
        produtos["preco_base"].to_numpy()[produto] * rng.uniform(*VARIACAO_DO_PRECO_NO_PEDIDO, m), 2
    )
    itens = pd.DataFrame(
        {
            "pedido_id": item_do_pedido,
            "produto_id": produtos["produto_id"].to_numpy()[produto],
            "quantidade": rng.integers(1, MAX_QUANTIDADE_POR_ITEM + 1, m),
            "preco_unitario": preco,
        }
    )
    # O mesmo produto aparece uma vez por pedido; o primeiro item de cada pedido sempre fica.
    return itens.drop_duplicates(["pedido_id", "produto_id"], ignore_index=True).assign(
        total_item=lambda t: np.round(t["quantidade"] * t["preco_unitario"], 2)
    )


def _datas(rng: np.random.Generator, inicio: np.ndarray | np.datetime64, fim: date, n: int) -> list[date]:
    """Datas sorteadas entre o início (um por linha, ou um só) e o fim, com os dois inclusos."""
    dias = (np.datetime64(fim) - inicio).astype(np.int64) + 1
    sorteio = (rng.random(n) * dias).astype(np.int64)
    return (inicio + sorteio).astype("datetime64[D]").tolist()
