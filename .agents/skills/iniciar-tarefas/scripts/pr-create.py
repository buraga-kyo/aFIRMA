#!/usr/bin/env python3
"""Abre um PR por issue para main, com prévia e verificação após escrita."""
import argparse
import json
import re
import subprocess
from pathlib import Path
from projeto import REPO, gh, issue, item_for
from metadados import PROJECT_TITLE, sync_pr

p = argparse.ArgumentParser()
p.add_argument('worktree')
p.add_argument('number', type=int)
p.add_argument('--title', required=True)
p.add_argument('--body-file', required=True)
p.add_argument('--execute', action='store_true')
p.add_argument('--teste-aprovado', action='store_true')
p.add_argument('--texto-aprovado', action='store_true')
a = p.parse_args()
if a.execute and not (a.teste_aprovado and a.texto_aprovado):
    p.error('A abertura exige aceite do teste manual e aprovação posterior do título e da descrição.')
wt = Path(a.worktree).resolve()
branch = subprocess.run(['git', '-C', str(wt), 'branch', '--show-current'], text=True, capture_output=True, check=True).stdout.strip()
if not branch.startswith(f'{a.number}-'):
    raise SystemExit('Branch não corresponde à issue')
body = Path(a.body_file).read_text()
if not re.search(rf'(?m)^Refs #{a.number}\s*$', body):
    raise SystemExit('Corpo precisa de Refs #<issue>')
if not re.match(r'^(feat|fix|docs|refactor|test|chore|perf|build|ci)(\([^)]+\))?: .+', a.title):
    raise SystemExit('Título precisa seguir tipo(escopo): ação')
guard = Path(__file__).with_name('voz-guard.sh')
subprocess.run(['bash', str(guard), a.body_file], check=True, capture_output=True)
subprocess.run(['bash', str(guard), '-'], input=a.title, text=True, check=True, capture_output=True)
subprocess.run(['python3', str(Path(__file__).with_name('receita-guard.py')), a.body_file], check=True)
i = issue(a.number)
if not i['assignees'] or not i['labels'] or not i.get('milestone'):
    raise SystemExit('Issue sem assignee, label ou milestone; rode metadados.py claim ao pegar a tarefa')
item_for(i['url'])
existing = gh('pr', 'list', '--repo', REPO, '--head', branch, '--state', 'all', '--json', 'number,url,state,baseRefName', json_out=True)
if len(existing) > 1: raise SystemExit('Mais de um PR na branch; investigar')
if existing:
    pr = existing[0]
    if pr['baseRefName'] != 'main': raise SystemExit('PR existente não aponta para main')
    remote_body = gh('pr', 'view', str(pr['number']), '--repo', REPO, '--json', 'body', json_out=True)['body']
    if remote_body != body:
        if a.execute:
            gh('pr', 'edit', str(pr['number']), '--repo', REPO, '--body-file', a.body_file)
            verified = gh('pr', 'view', str(pr['number']), '--repo', REPO, '--json', 'body', json_out=True)['body']
            if verified != body: raise SystemExit('Corpo do PR inconclusivo; releia antes de tentar de novo')
        else:
            print('DRY RUN: atualizar receita e corpo do PR existente')
    sync_pr(argparse.Namespace(issue=a.number, pr=pr['number'], execute=a.execute))
    print(json.dumps(pr, ensure_ascii=False)); raise SystemExit(0)
if not a.execute:
    print(f'DRY RUN: PR {branch} -> main para {i["url"]}\n{a.title}\n{body}')
    raise SystemExit(0)
# Confirme o push no remoto antes de criar; saída ausente não justifica repetir.
remote = subprocess.run(['git', '-C', str(wt), 'ls-remote', '--exit-code', '--heads', 'origin', branch], capture_output=True)
if remote.returncode: raise SystemExit('Branch não encontrada no remoto; faça push e verifique')
cmd = ['gh', 'pr', 'create', '--repo', REPO, '--base', 'main', '--head', branch, '--title', a.title, '--body-file', a.body_file,
       '--milestone', i['milestone']['title'], '--project', PROJECT_TITLE]
for assignee in i['assignees']: cmd += ['--assignee', assignee['login']]
for label in i['labels']: cmd += ['--label', label['name']]
proc = subprocess.run(cmd, cwd=wt, text=True, capture_output=True)
after = gh('pr', 'list', '--repo', REPO, '--head', branch, '--state', 'all', '--json', 'number,url,state,baseRefName', json_out=True)
if len(after) != 1 or after[0]['baseRefName'] != 'main':
    raise SystemExit(f'PR inconclusivo: {proc.stderr.strip()}; leia o GitHub antes de tentar de novo')
sync_pr(argparse.Namespace(issue=a.number, pr=after[0]['number'], execute=True))
print(json.dumps(after[0], ensure_ascii=False))
