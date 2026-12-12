"""Linha de comando: uv run gerador --saida data --semente 42."""

from __future__ import annotations

import argparse
import re
from pathlib import Path

from gerador.arquivos import NOME_DO_MANIFESTO, gravar
from gerador.dados import Tamanhos, gerar

VERSAO_VALIDA = re.compile(r"[0-9]+(\.[0-9]+)*")


def main(argv: list[str] | None = None) -> int:
    args = _argumentos(argv)
    tamanhos = Tamanhos(args.clientes, args.produtos, args.pedidos)
    parametros = {
        "semente": args.semente,
        "clientes": args.clientes,
        "produtos": args.produtos,
        "pedidos": args.pedidos,
    }
    gerados = gravar(gerar(tamanhos, args.semente).por_nome(), args.saida, args.versao, parametros)
    for gerado in gerados:
        linhas = f"{gerado.num_linhas:,}".replace(",", ".")
        print(f"{gerado.caminho}: {linhas} linhas, SHA-256 {gerado.hash_sha256}")
    print(f"Manifesto em {args.saida / NOME_DO_MANIFESTO}")
    return 0


def _argumentos(argv: list[str] | None) -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        prog="gerador",
        description="Gera clientes, produtos, pedidos e itens de pedido em Parquet, com um manifesto.",
    )
    parser.add_argument("--saida", type=Path, default=Path("data"), help="pasta dos arquivos (padrão: data)")
    parser.add_argument("--semente", type=int, default=42, help="a mesma semente gera os mesmos arquivos")
    parser.add_argument("--versao", type=_versao, default="1.0", help="versão dos datasets, como 1.0 ou 2.1")
    parser.add_argument("--clientes", type=_positivo, default=10_000)
    parser.add_argument("--produtos", type=_positivo, default=500)
    parser.add_argument("--pedidos", type=_positivo, default=50_000)
    return parser.parse_args(argv)


def _positivo(texto: str) -> int:
    try:
        numero = int(texto)
    except ValueError:
        raise argparse.ArgumentTypeError(f"{texto} não é um número inteiro") from None
    if numero < 1:
        raise argparse.ArgumentTypeError(f"precisa ser maior que zero, veio {numero}")
    return numero


def _versao(texto: str) -> str:
    if not VERSAO_VALIDA.fullmatch(texto):
        raise argparse.ArgumentTypeError(f"use números separados por ponto, como 1.0; veio {texto!r}")
    return texto


if __name__ == "__main__":
    raise SystemExit(main())
