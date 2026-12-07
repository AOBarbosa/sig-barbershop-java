#!/usr/bin/env python3
"""Resumo da cobertura JaCoCo em Markdown (issue #53).

Lê target/site/jacoco/jacoco.csv (gerado por ``mvn verify``) e escreve
docs/verification/COBERTURA.md com a cobertura de linhas, ramos e métodos, total e por pacote.

    mvn verify                                  # testes + relatório (target/site/jacoco/index.html)
    python3 scripts/coverage-report.py          # resumo versionado
    python3 scripts/coverage-report.py --note "texto"   # registra como os testes foram rodados

Só a biblioteca padrão do Python 3 é usada.
"""

from __future__ import annotations

import argparse
import csv
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CSV = ROOT / "target/site/jacoco/jacoco.csv"
OUT = ROOT / "docs/verification/COBERTURA.md"
PREFIX = "br.ufrn.sigbarbershop."
METRICS = (("LINE", "Linhas"), ("BRANCH", "Ramos"), ("METHOD", "Métodos"), ("INSTRUCTION", "Instruções"))


def pct(covered: int, missed: int) -> str:
    total = covered + missed
    return "—" if total == 0 else f"{100.0 * covered / total:.1f}%"


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    parser.add_argument("--note", default="", help="como os testes foram rodados (aparece no relatório)")
    args = parser.parse_args()
    if not CSV.exists():
        print(f"{CSV} não encontrado: rode 'mvn verify' antes")
        return 2

    by_package: dict[str, dict[str, list[int]]] = defaultdict(lambda: defaultdict(lambda: [0, 0]))
    totals: dict[str, list[int]] = defaultdict(lambda: [0, 0])
    with CSV.open(encoding="utf-8") as f:
        for row in csv.DictReader(f):
            package = row["PACKAGE"].removeprefix(PREFIX)
            for key, _ in METRICS:
                covered, missed = int(row[f"{key}_COVERED"]), int(row[f"{key}_MISSED"])
                by_package[package][key][0] += covered
                by_package[package][key][1] += missed
                totals[key][0] += covered
                totals[key][1] += missed

    header = "| Pacote | " + " | ".join(label for _, label in METRICS) + " |"
    lines = [
        "# Cobertura de testes (JaCoCo)",
        "",
        "Gerado por `scripts/coverage-report.py` a partir de `target/site/jacoco/jacoco.csv` (`mvn verify`). "
        "O relatório navegável fica em `target/site/jacoco/index.html`.",
        "",
    ]
    if args.note:
        lines += [args.note, ""]
    lines += [
        "## Total",
        "",
        "| " + " | ".join(label for _, label in METRICS) + " |",
        "|" + "---:|" * len(METRICS),
        "| " + " | ".join(pct(*totals[key]) for key, _ in METRICS) + " |",
        "",
        "## Por pacote",
        "",
        header,
        "|---|" + "---:|" * len(METRICS),
    ]
    for package in sorted(by_package):
        values = by_package[package]
        lines.append(f"| `{package}` | " + " | ".join(pct(*values[key]) for key, _ in METRICS) + " |")
    OUT.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print("cobertura: " + ", ".join(f"{label.lower()} {pct(*totals[key])}" for key, label in METRICS)
          + f" -> {OUT.relative_to(ROOT)}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
