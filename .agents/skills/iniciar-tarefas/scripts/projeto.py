#!/usr/bin/env python3
"""Operações verificadas no Project #6 da aFIRMA. Requer gh autenticado."""
import argparse
import json
import re
import subprocess
import sys
import time
from pathlib import Path

REPO = 'buraga-kyo/aFIRMA'
OWNER = 'buraga-kyo'
NUMBER = '6'
PROJECT_TITLE = 'aFIRMA | Engenharia de Software'
STATUSES = {'A FAZER', 'EM ANDAMENTO', 'EM REVISÃO', 'INVALIDADO PELO QA', 'EM TESTES', 'EM PRODUÇÂO'}


def gh(*args, json_out=False):
    p = subprocess.run(['gh', *args], text=True, capture_output=True)
    if p.returncode:
        raise SystemExit(f'gh falhou ({p.returncode}): {p.stderr.strip()}')
    return json.loads(p.stdout) if json_out else p.stdout.strip()


def project():
    data = gh('project', 'view', NUMBER, '--owner', OWNER, '--format', 'json', json_out=True)
    if data.get('title') != PROJECT_TITLE:
        raise SystemExit('Project #6 não é o aFIRMA esperado')
    return data


def field():
    fields = gh('project', 'field-list', NUMBER, '--owner', OWNER, '--format', 'json', json_out=True)['fields']
    status = next((f for f in fields if f['name'] == 'Status'), None)
    if not status or not STATUSES <= {o['name'] for o in status['options']}:
        raise SystemExit('Campo Status mudou; conferir Project antes de escrever')
    return status


def items():
    return gh('project', 'item-list', NUMBER, '--owner', OWNER, '--format', 'json', '--limit', '1000', json_out=True)['items']


def issue(number):
    data = gh('issue', 'view', str(number), '--repo', REPO, '--json', 'id,number,title,body,url,state,assignees,labels,milestone,closedAt,projectItems', json_out=True)
    if data['number'] != number:
        raise SystemExit('Issue divergente')
    return data


def item_for(url):
    found = [i for i in items() if i.get('content', {}).get('url') == url]
    if len(found) != 1:
        raise SystemExit(f'Esperado 1 item no Project para {url}; encontrados {len(found)}')
    return found[0]


def do_scan(args):
    project()
    for i in items():
        c = i.get('content', {})
        if c.get('repository') == REPO:
            print(f"{c.get('number','?')}\t{i.get('status','?')}\t{i.get('title','?')}\t{c.get('url','')}")


def do_get(args):
    data = issue(args.number)
    data['project_item'] = item_for(data['url'])
    print(json.dumps(data, ensure_ascii=False, indent=2))


def do_move(args):
    if args.to not in STATUSES:
        raise SystemExit('Status não pertence ao fluxo aFIRMA')
    p = project()
    f = field()
    i = issue(args.number)
    item = item_for(i['url'])
    if item.get('status') == args.to:
        print('Já está no status pedido; nenhuma escrita')
        return
    option = next(o for o in f['options'] if o['name'] == args.to)
    cmd = ['project', 'item-edit', '--id', item['id'], '--project-id', p['id'], '--field-id', f['id'], '--single-select-option-id', option['id']]
    if args.dry_run:
        print(f"DRY RUN: #{args.number}: {item.get('status')} -> {args.to}")
        return
    gh(*cmd)
    actual = None
    for attempt in range(3):
        actual = item_for(i['url']).get('status')
        if actual == args.to: break
        if attempt < 2: time.sleep(1)
    if actual != args.to:
        raise SystemExit(f'Escrita inconclusiva após 3 leituras; status atual {actual}. Não repetir sem investigar.')
    print(f'#{args.number}: {actual}')


def do_create(args):
    project()
    body = Path(args.body_file).read_text()
    if not body.strip():
        raise SystemExit('Corpo vazio')
    title = args.title.strip()
    if len(title) < 8:
        raise SystemExit('Título curto demais')
    labels = {x['name'] for x in gh('label', 'list', '--repo', REPO, '--limit', '1000', '--json', 'name', json_out=True)}
    milestones = {x['title'] for x in gh('api', f'repos/{REPO}/milestones?state=all&per_page=100', json_out=True)}
    if args.label not in labels or args.milestone not in milestones:
        raise SystemExit('Label ou milestone inexistente; escolha/crie antes de abrir a issue')
    existing = gh('issue', 'list', '--repo', REPO, '--state', 'all', '--limit', '1000', '--json', 'number,title,url', json_out=True)
    duplicates = [i for i in existing if i['title'].casefold() == title.casefold()]
    if duplicates:
        raise SystemExit('Título já existe: ' + ', '.join(i['url'] for i in duplicates))
    if args.dry_run:
        print(f'DRY RUN: criar issue "{title}"; assignee {args.assignee}; label {args.label}; milestone {args.milestone}; Project #6\n{body}')
        return
    url = gh('issue', 'create', '--repo', REPO, '--title', title, '--body-file', args.body_file,
             '--assignee', args.assignee, '--label', args.label, '--milestone', args.milestone, '--project', PROJECT_TITLE)
    if not re.fullmatch(r'https://github\.com/buraga-kyo/aFIRMA/issues/\d+', url):
        raise SystemExit(f'Criação inconclusiva: {url}; consulte issues antes de repetir')
    for attempt in range(4):
        try:
            item_for(url)
            break
        except SystemExit:
            if attempt == 3: raise
            time.sleep(1)
    created = issue(int(url.rsplit('/', 1)[-1]))
    if not created['assignees'] or args.label not in {x['name'] for x in created['labels']} or (created.get('milestone') or {}).get('title') != args.milestone:
        raise SystemExit('Issue criada com metadados incompletos; releia e use metadados.py claim antes de trabalhar')
    print(url)


def do_ensure(args):
    project()
    i = issue(args.number)
    matches = [x for x in items() if x.get('content', {}).get('url') == i['url']]
    if len(matches) > 1:
        raise SystemExit('Issue duplicada no Project; investigar')
    if matches:
        print(f'Já vinculada: {i["url"]}')
        return
    if args.dry_run:
        print(f'DRY RUN: vincular {i["url"]} ao Project #6')
        return
    gh('project', 'item-add', NUMBER, '--owner', OWNER, '--url', i['url'])
    item_for(i['url'])
    print(f'Vinculada: {i["url"]}')


def main():
    ap = argparse.ArgumentParser()
    sub = ap.add_subparsers(dest='command', required=True)
    sub.add_parser('scan')
    g = sub.add_parser('get'); g.add_argument('number', type=int)
    m = sub.add_parser('move'); m.add_argument('number', type=int); m.add_argument('--to', required=True); m.add_argument('--dry-run', action='store_true')
    c = sub.add_parser('create'); c.add_argument('--title', required=True); c.add_argument('--body-file', required=True); c.add_argument('--assignee', default='@me'); c.add_argument('--label', required=True); c.add_argument('--milestone', required=True); c.add_argument('--dry-run', action='store_true')
    e = sub.add_parser('ensure-project'); e.add_argument('number', type=int); e.add_argument('--dry-run', action='store_true')
    args = ap.parse_args()
    {'scan': do_scan, 'get': do_get, 'move': do_move, 'create': do_create, 'ensure-project': do_ensure}[args.command](args)


if __name__ == '__main__':
    main()
