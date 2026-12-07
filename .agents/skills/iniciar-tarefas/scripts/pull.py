#!/usr/bin/env python3
"""Captura contexto verificável de uma issue em arquivos do lote."""
import argparse
import json
import subprocess
from pathlib import Path
from projeto import REPO, gh, issue, item_for

p=argparse.ArgumentParser()
p.add_argument('number',type=int)
p.add_argument('--clone',required=True)
p.add_argument('--lote-dir',required=True)
a=p.parse_args()
repo=Path(a.clone).resolve()
if not (repo/'.git').exists(): raise SystemExit('Clone local inválido')
root=Path(a.lote_dir).resolve()
out=root/str(a.number)
if out.exists() and any(out.iterdir()): raise SystemExit(f'Pacote já existe em {out}; leia antes de recapturar')
i=issue(a.number)
item=item_for(i['url'])
triage=subprocess.run(['python3',str(Path(__file__).with_name('triagem.py')),str(a.number),str(repo)],text=True,capture_output=True)
if triage.returncode: raise SystemExit(triage.stderr.strip())
t=json.loads(triage.stdout)
comments=gh('issue','view',str(a.number),'--repo',REPO,'--json','comments',json_out=True)['comments']
sha=subprocess.run(['git','-C',str(repo),'rev-parse','origin/main'],text=True,capture_output=True,check=True).stdout.strip()
meta={'number':a.number,'url':i['url'],'title':i['title'],'state':i['state'],'status':item.get('status'),'assignees':[x['login'] for x in i['assignees']],'labels':[x['name'] for x in i['labels']],'milestone':(i.get('milestone') or {}).get('title'),'triage':t,'base_sha':sha,'repo':str(repo)}
lines=[f'# #{a.number} {i["title"]}', '',f'URL: {i["url"]}',f'Status: {meta["status"]}',f'Assignees: {", ".join(meta["assignees"])}',f'Labels: {", ".join(meta["labels"])}',f'Milestone: {meta["milestone"] or "(nenhum)"}',f'Triagem: {t["veredito"]}','','## Descrição','',i['body'] or '(sem descrição)','','## Comentários','']
for c in comments:
    lines.extend([f'### {c["author"]["login"]} em {c["createdAt"]}','',c['body'],''])
out.mkdir(parents=True,exist_ok=True)
(out/'fila.md').write_text('\n'.join(lines))
(out/'meta.json').write_text(json.dumps(meta,ensure_ascii=False,indent=2)+'\n')
print(out)
