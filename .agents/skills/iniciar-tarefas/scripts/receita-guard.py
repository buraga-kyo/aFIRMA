#!/usr/bin/env python3
"""Exige uma receita manual navegável no corpo público do PR."""
import re
import sys
from pathlib import Path

if len(sys.argv) != 2:
    raise SystemExit('Uso: receita-guard.py <pr.md>')
body = Path(sys.argv[1]).read_text()
match = re.search(r'(?ms)^## Como testar\s*\n(.*?)(?=^## |\Z)', body)
if not match:
    raise SystemExit('PR sem seção ## Como testar')
recipe = match.group(1).strip()
links = re.findall(r'\[[^]]+\]\((https?://[^)]+)\)', recipe)
if not links:
    raise SystemExit('Receita sem links Markdown diretos para os ambientes ou artefatos de teste')
steps = re.findall(r'(?ms)^\d+\.\s+(.+?)(?=^\d+\.\s+|\Z)', recipe)
if not steps:
    raise SystemExit('Receita sem passos numerados')
if any(not re.search(r'(?i)esperad[oa]\s*:', step) for step in steps):
    raise SystemExit('Cada passo precisa de Esperado: com resultado observável')
if re.search(r'(?i)<(?:url|passo|resultado|credencial)', recipe):
    raise SystemExit('Receita contém marcador não preenchido')
