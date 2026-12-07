#!/usr/bin/env python3
"""Arquivo narrativo semanal e checagem de cobertura do lote."""
import argparse
import datetime as dt
import json
import os
import re
from zoneinfo import ZoneInfo
from pathlib import Path

ROOT = Path(os.environ.get('AFIRMA_WEEKLY_DIR', str(Path.cwd() / 'work' / 'afirma-semana'))).resolve()

def file_for(kind, date):
    if kind not in ('segunda', 'sexta'): raise SystemExit('Tipo inválido')
    day = dt.date.fromisoformat(date) if date else dt.datetime.now(ZoneInfo('America/Sao_Paulo')).date()
    start = day - dt.timedelta(days=day.weekday())
    end = start + dt.timedelta(days=4)
    return ROOT / f'{start.isoformat()}-a-{end.isoformat()}-{kind}.md'

def main():
    ap = argparse.ArgumentParser()
    sub = ap.add_subparsers(dest='cmd', required=True)
    for name in ('path','init','show'):
        x = sub.add_parser(name); x.add_argument('kind', choices=('segunda','sexta')); x.add_argument('--date')
    c = sub.add_parser('check'); c.add_argument('--lote', required=True); c.add_argument('--file', required=True)
    a = ap.parse_args()
    if a.cmd == 'check':
        data = json.loads(Path(a.lote).read_text())
        body = Path(a.file).read_text()
        missing = [n for n in data['tasks'] if not re.search(rf'\(#{re.escape(n)}\)', body)]
        if missing: raise SystemExit('Issues ausentes no relato: ' + ', '.join('#'+n for n in missing))
        print(f'cobertura semanal: {len(data["tasks"])} issues'); return
    path = file_for(a.kind, a.date)
    if a.cmd == 'path': print(path); return
    if a.cmd == 'show': print(path.read_text()); return
    path.parent.mkdir(parents=True, exist_ok=True)
    if not path.exists():
        start, end = path.name[:10], path.name[13:23]
        if a.kind == 'sexta':
            text = f'# aFIRMA | {start} a {end} | O que fiz\n\n## Entregas\n\n## Em andamento e bloqueios\n\n## Próxima semana\n'
        else:
            text = f'# aFIRMA | {start} a {end} | O que vou fazer\n\n## Prioridades\n\n## Carregado da semana anterior\n\n## Decisões necessárias\n'
        path.write_text(text)
    print(path)
if __name__ == '__main__': main()
