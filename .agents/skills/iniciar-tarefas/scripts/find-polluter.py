#!/usr/bin/env python3
"""Localiza primeiro teste isolado que cria um alvo que deveria ficar ausente."""
import argparse
import glob
import shlex
import subprocess
from pathlib import Path

p = argparse.ArgumentParser()
p.add_argument('target')
p.add_argument('tests_glob')
p.add_argument('--command', required=True, help='comando com {} como argumento do arquivo')
a = p.parse_args()
target = Path(a.target)
if target.exists(): raise SystemExit('Alvo já existe antes do diagnóstico; limpe o ambiente')
files = sorted(glob.glob(a.tests_glob, recursive=True))
if not files: raise SystemExit('Nenhum teste encontrado; não há veredito')
args = shlex.split(a.command)
if args.count('{}') != 1: raise SystemExit('Comando deve conter exatamente um {}')
for file in files:
    cmd = [file if x == '{}' else x for x in args]
    proc = subprocess.run(cmd)
    if target.exists():
        raise SystemExit(f'POLUIDOR: {file} (teste saiu {proc.returncode})')
    if proc.returncode:
        raise SystemExit(f'Teste {file} falhou sem criar alvo; diagnóstico interrompido')
print('Nenhum teste isolado criou o alvo; investigue ordem ou paralelismo')
