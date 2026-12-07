#!/usr/bin/env python3
"""Comentários, labels e entrega pública com preview e recuperação por leitura."""
import argparse
import json
import tempfile
from urllib.parse import urlparse
import subprocess
from pathlib import Path
from projeto import REPO, gh, issue, item_for


def comments(number):
    pages = gh('api', f'repos/{REPO}/issues/{number}/comments?per_page=100', '--paginate', '--slurp', json_out=True)
    return [comment for page in pages for comment in page]


def body_from(path):
    body = Path(path).read_text().strip()
    if not body or len(body.splitlines()) > 15:
        raise SystemExit('Comentário vazio ou acima de 15 linhas')
    guard = Path(__file__).with_name('voz-guard.sh')
    subprocess.run(['bash', str(guard), path], check=True, capture_output=True)
    return body


def comment(number, path, execute):
    body = body_from(path)
    i = issue(number)
    prior = [c for c in comments(number) if c['body'].strip() == body]
    if prior:
        print(f'Comentário já existe: {prior[-1]["html_url"]}')
        return
    if not execute:
        print(f'DRY RUN: comentário em {i["url"]}:\n{body}')
        return
    gh('issue', 'comment', str(number), '--repo', REPO, '--body-file', path)
    after = [c for c in comments(number) if c['body'].strip() == body]
    if len(after) != 1:
        raise SystemExit('Resultado do comentário inconclusivo; leia a issue antes de tentar de novo')
    print(after[0]['html_url'])


def label(number, name, execute):
    i = issue(number)
    names = {x['name'] for x in i['labels']}
    if name in names:
        print('Label já presente; nenhuma escrita')
        return
    available = gh('label', 'list', '--repo', REPO, '--limit', '1000', '--json', 'name', json_out=True)
    if name not in {x['name'] for x in available}:
        raise SystemExit('Label não existe no repositório')
    if not execute:
        print(f'DRY RUN: adicionar label {name} em {i["url"]}')
        return
    gh('issue', 'edit', str(number), '--repo', REPO, '--add-label', name)
    if name not in {x['name'] for x in issue(number)['labels']}:
        raise SystemExit('Label inconclusiva; releia antes de repetir')
    print(f'Label adicionada: {name}')


def publish(args):
    i = issue(args.number)
    item_for(i['url'])
    p = subprocess.run([str(Path(__file__).with_name('verify-merged.sh')), str(args.pr)], text=True, capture_output=True)
    if p.returncode:
        raise SystemExit(p.stderr.strip() or 'PR não provado em main')
    body = body_from(args.body_file)
    if not args.execute:
        print(f'DRY RUN: publicar #{args.number} após {p.stdout.strip()}:\n{body}\nFechar issue e mover para EM PRODUÇÂO')
        return
    comment(args.number, args.body_file, True)
    if i['state'] != 'CLOSED':
        gh('issue', 'close', str(args.number), '--repo', REPO)
        if issue(args.number)['state'] != 'CLOSED':
            raise SystemExit('Fechamento inconclusivo; não mova status sem investigar')
    subprocess.run(['python3', str(Path(__file__).with_name('projeto.py')), 'move', str(args.number), '--to', 'EM PRODUÇÂO'], check=True)


def main():
    ap = argparse.ArgumentParser()
    sub = ap.add_subparsers(dest='cmd', required=True)
    for name in ('comment', 'label', 'publish', 'attach-link'):
        p = sub.add_parser(name)
        p.add_argument('number', type=int)
        if name == 'label': p.add_argument('--add', required=True)
        elif name == 'attach-link':
            p.add_argument('--url', required=True); p.add_argument('--description', required=True)
        else: p.add_argument('--body-file', required=True)
        if name == 'publish': p.add_argument('--pr', type=int, required=True)
        p.add_argument('--execute', action='store_true')
        p.add_argument('--aprovado-pelo-usuario', action='store_true')
    a = ap.parse_args()
    if a.execute and not a.aprovado_pelo_usuario:
        raise SystemExit('Escrita pública exige preview e aprovação explícita do usuário')
    if a.cmd == 'comment': comment(a.number, a.body_file, a.execute)
    elif a.cmd == 'label': label(a.number, a.add, a.execute)
    elif a.cmd == 'attach-link':
        u = urlparse(a.url)
        if u.scheme != 'https' or not u.netloc or any(x in a.description for x in '[]\n'):
            raise SystemExit('Link HTTPS e descrição simples são obrigatórios')
        with tempfile.TemporaryDirectory() as tmp:
            file = Path(tmp) / 'anexo.md'
            file.write_text(f'Arquivo: [{a.description}]({a.url})\n')
            comment(a.number, str(file), a.execute)
    else: publish(a)

if __name__ == '__main__': main()
