import json
from datetime import date
from pathlib import Path

import pyarrow.parquet as pq
import pytest

from gerador.__main__ import main
from gerador.arquivos import ESQUEMAS, NOME_DO_MANIFESTO, sha256
from gerador.dados import (
    CATEGORIAS,
    FIM_DOS_PEDIDOS,
    INICIO_DOS_PEDIDOS,
    MAX_QUANTIDADE_POR_ITEM,
    SEGMENTOS,
    STATUS_DE_PAGAMENTO,
)

PEQUENO = ["--clientes", "200", "--produtos", "30", "--pedidos", "500"]
TABELAS = ("clientes", "produtos", "pedidos", "itens_pedido")


def gerar_em(pasta: Path, *extras: str) -> dict:
    assert main(["--saida", str(pasta), *PEQUENO, *extras]) == 0
    return json.loads((pasta / NOME_DO_MANIFESTO).read_text(encoding="utf-8"))


@pytest.fixture(scope="module")
def gerado(tmp_path_factory):
    pasta = tmp_path_factory.mktemp("dados")
    manifesto = gerar_em(pasta)
    tabelas = {
        d["nome"]: pq.read_table(pasta / d["caminho"]).to_pandas() for d in manifesto["datasets"]
    }
    return pasta, manifesto, tabelas


def test_manifesto_traz_linhas_e_hash_de_cada_arquivo(gerado):
    pasta, manifesto, _ = gerado
    assert [d["nome"] for d in manifesto["datasets"]] == list(TABELAS)
    assert manifesto["parametros"] == {"semente": 42, "clientes": 200, "produtos": 30, "pedidos": 500}
    for dataset in manifesto["datasets"]:
        arquivo = pasta / dataset["caminho"]
        assert dataset["versao"] == "1.0"
        assert arquivo.name == f"{dataset['nome']}_v1_0.parquet"
        assert dataset["numLinhas"] == pq.read_metadata(arquivo).num_rows
        assert dataset["hashSha256"] == sha256(arquivo)


def test_arquivos_seguem_o_esquema_com_snappy(gerado):
    pasta, manifesto, _ = gerado
    for dataset in manifesto["datasets"]:
        arquivo = pq.ParquetFile(pasta / dataset["caminho"])
        assert arquivo.schema_arrow.remove_metadata() == ESQUEMAS[dataset["nome"]]
        assert arquivo.metadata.row_group(0).column(0).compression == "SNAPPY"


def test_mesma_semente_gera_os_mesmos_arquivos(gerado, tmp_path):
    _, manifesto, _ = gerado
    assert gerar_em(tmp_path / "de-novo")["datasets"] == manifesto["datasets"]
    outra = gerar_em(tmp_path / "outra", "--semente", "7")["datasets"]
    assert all(a["hashSha256"] != b["hashSha256"] for a, b in zip(outra, manifesto["datasets"]))


def test_tamanhos_pedidos(gerado):
    _, _, t = gerado
    assert len(t["clientes"]) == 200
    assert len(t["produtos"]) == 30
    assert len(t["pedidos"]) == 500
    assert t["itens_pedido"]["pedido_id"].nunique() == 500


def test_integridade_referencial(gerado):
    _, _, t = gerado
    assert t["clientes"]["cliente_id"].is_unique
    assert t["produtos"]["produto_id"].is_unique
    assert t["pedidos"]["pedido_id"].is_unique
    assert t["pedidos"]["cliente_id"].isin(t["clientes"]["cliente_id"]).all()
    assert t["itens_pedido"]["pedido_id"].isin(t["pedidos"]["pedido_id"]).all()
    assert t["itens_pedido"]["produto_id"].isin(t["produtos"]["produto_id"]).all()
    assert not t["itens_pedido"].duplicated(["pedido_id", "produto_id"]).any()


def test_total_do_pedido_e_a_soma_dos_itens(gerado):
    _, _, t = gerado
    itens = t["itens_pedido"]
    assert ((itens["quantidade"] * itens["preco_unitario"] - itens["total_item"]).abs() < 0.005).all()
    soma = itens.groupby("pedido_id")["total_item"].sum()
    pedidos = t["pedidos"].set_index("pedido_id")
    assert ((pedidos["total"] - soma.reindex(pedidos.index)).abs() < 0.005).all()


def test_valores_dentro_dos_dominios(gerado):
    _, _, t = gerado
    assert set(t["clientes"]["segmento"]) <= set(SEGMENTOS)
    assert set(t["pedidos"]["status_pagamento"]) <= set(STATUS_DE_PAGAMENTO)
    produtos = t["produtos"]
    assert set(produtos["categoria"]) <= set(CATEGORIAS)
    assert (produtos["custo"] < produtos["preco_base"]).all()
    for categoria, (minimo, maximo) in CATEGORIAS.items():
        precos = produtos.loc[produtos["categoria"] == categoria, "preco_base"]
        assert precos.between(minimo, maximo).all()
    assert t["itens_pedido"]["quantidade"].between(1, MAX_QUANTIDADE_POR_ITEM).all()


def test_cliente_so_compra_depois_de_se_cadastrar(gerado):
    _, _, t = gerado
    pedidos = t["pedidos"].merge(t["clientes"], on="cliente_id")
    assert pedidos["data_pedido"].between(INICIO_DOS_PEDIDOS, FIM_DOS_PEDIDOS).all()
    assert (pedidos["data_pedido"] >= pedidos["cadastrado_em"]).all()
    assert isinstance(pedidos["data_pedido"].iloc[0], date)


def test_versao_entra_no_nome_dos_arquivos(tmp_path):
    manifesto = gerar_em(tmp_path, "--versao", "2.1")
    assert manifesto["datasets"][0]["caminho"] == "clientes_v2_1.parquet"
    assert {d["versao"] for d in manifesto["datasets"]} == {"2.1"}


@pytest.mark.parametrize(
    "argumentos",
    [["--clientes", "0"], ["--pedidos", "-3"], ["--produtos", "dez"], ["--versao", "../1"], ["--versao", "1."]],
)
def test_argumentos_invalidos_param_com_erro(argumentos, tmp_path, capsys):
    with pytest.raises(SystemExit) as saida:
        main(["--saida", str(tmp_path), *argumentos])
    assert saida.value.code == 2
    assert "gerador: error:" in capsys.readouterr().err
    assert not (tmp_path / NOME_DO_MANIFESTO).exists()
