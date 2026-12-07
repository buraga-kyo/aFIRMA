#!/usr/bin/env python3
"""Classifica issue, branch e PR antes de abrir worktree ou criar trabalho duplicado."""
import json
import re
import subprocess
import sys
from pathlib import Path
from projeto import item_for

REPO = 'buraga-kyo/aFIRMA'

def gh(*args):
    p = subprocess.run(['gh', *args], text=True, capture_output=True)
    if p.returncode:
        raise SystemExit(p.stderr.strip() or f'gh falhou: {args}')
    return json.loads(p.stdout)

if len(sys.argv) not in (2, 3) or not sys.argv[1].isdigit():
    raise SystemExit('uso: triagem.py <numero-da-issue> [clone-local]')
n = int(sys.argv[1])
i = gh('issue', 'view', str(n), '--repo', REPO, '--json', 'number,title,url,state,assignees,body,closedAt')
try:
    item = item_for(i['url'])
except SystemExit:
    item = None
project_prs = set(item.get('linked pull requests') or []) if item else set()
prs = gh('pr', 'list', '--repo', REPO, '--state', 'all', '--limit', '1000', '--json', 'number,title,url,state,isDraft,headRefName,baseRefName,body,mergedAt')
linked = [p for p in prs if re.search(rf'(?<!\d)#\s*{n}(?!\d)', p.get('body') or '') or re.match(rf'{n}(?:-|$)', p['headRefName']) or p['url'] in project_prs]
status = item.get('status') if item else None
branches = []
if len(sys.argv) == 3:
    repo_path = Path(sys.argv[2])
    p = subprocess.run(['git', '-C', str(repo_path), 'branch', '--all', '--format=%(refname:short)'], text=True, capture_output=True)
    if p.returncode: raise SystemExit(f'git branch falhou: {p.stderr.strip()}')
    branches = [b for b in p.stdout.splitlines() if re.search(rf'(^|/){n}-', b)]
assignees = [a['login'] for a in i['assignees']]
me = subprocess.run(['gh', 'api', 'user', '--jq', '.login'], text=True, capture_output=True)
if me.returncode: raise SystemExit('Não foi possível confirmar assignee')
if me.stdout.strip() not in assignees:
    verdict = 'OUTRO_ASSIGNEE'
elif item is None:
    verdict = 'FORA_DO_PROJECT'
elif status == 'INVALIDADO PELO QA':
    verdict = 'CORRIGIR_QA'
elif i['state'] == 'CLOSED' or status == 'EM PRODUÇÂO':
    verdict = 'CONCLUIDA'
elif len([p for p in linked if p['state'] == 'OPEN']) > 1:
    verdict = 'AMBIGUO_MULTIPLOS_PRS'
elif any(p['state'] == 'OPEN' for p in linked):
    verdict = 'OPEN_PR'
elif linked:
    verdict = 'PR_FECHADO_SEM_MERGE'
elif len(branches) > 1:
    verdict = 'AMBIGUO_BRANCHES'
elif branches:
    verdict = 'BRANCH_EXISTENTE'
else:
    verdict = 'FRESH'
print(json.dumps({'veredito': verdict, 'status': status, 'issue': {'number': n, 'title': i['title'], 'url': i['url'], 'state': i['state'], 'assignees': [a['login'] for a in i['assignees']]}, 'prs': linked, 'branches': branches}, ensure_ascii=False, indent=2))
