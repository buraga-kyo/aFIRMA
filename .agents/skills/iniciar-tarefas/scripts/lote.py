#!/usr/bin/env python3
"""Telemetria persistente, isolada por sessão, uma entrada por issue."""
import argparse
import datetime as dt
import json
import os
import tempfile
from pathlib import Path
from zoneinfo import ZoneInfo

ROOT = Path(os.environ.get('AFIRMA_LEDGER_DIR', str(Path.cwd() / 'work' / 'afirma-lotes'))).resolve()
SESSION = os.environ.get('CODEX_THREAD_ID') or os.environ.get('AFIRMA_SESSION_ID') or 'desconhecida'

def now(): return dt.datetime.now(dt.timezone.utc).isoformat()

def save(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    fd, tmp = tempfile.mkstemp(dir=path.parent, prefix='.lote-')
    try:
        with os.fdopen(fd, 'w') as f:
            json.dump(data, f, ensure_ascii=False, indent=2); f.write('\n'); f.flush(); os.fsync(f.fileno())
        os.replace(tmp, path)
    finally:
        if os.path.exists(tmp): os.unlink(tmp)

def load(path, mutate=False, resume=False):
    p = Path(path).resolve()
    if ROOT not in p.parents or not p.exists(): raise SystemExit('Lote inválido')
    data = json.loads(p.read_text())
    if mutate and data.get('closed'): raise SystemExit('Lote fechado')
    if mutate and not resume and data.get('session') not in (SESSION, 'desconhecida') and SESSION != 'desconhecida':
        raise SystemExit('Lote de outra sessão; use --retomar-sessao após verificar')
    return p, data

def main():
    ap = argparse.ArgumentParser()
    sub = ap.add_subparsers(dest='cmd', required=True)
    n = sub.add_parser('new'); n.add_argument('--model', required=True); n.add_argument('--effort', required=True)
    t = sub.add_parser('task'); t.add_argument('file'); t.add_argument('issue', type=int)
    for key in ('status','pr','claim','base_sha','worktree','gate','ci','browser_proof','note'):
        t.add_argument('--'+key.replace('_','-'))
    for key in ('qa_rounds','ci_attempts','review_rounds','review_caught','worker_respawns'):
        t.add_argument('--'+key.replace('_','-'), type=int)
    r = sub.add_parser('relay'); r.add_argument('file'); r.add_argument('--why', required=True)
    cite = sub.add_parser('cite'); cite.add_argument('file'); cite.add_argument('name')
    c = sub.add_parser('close'); c.add_argument('file'); c.add_argument('--semana')
    s = sub.add_parser('show'); s.add_argument('file')
    b = sub.add_parser('baseline'); b.add_argument('--last', type=int, default=10)
    for x in (t,r,cite,c): x.add_argument('--retomar-sessao', action='store_true')
    a = ap.parse_args()
    if a.cmd == 'new':
        if a.model in ('unknown','desconhecido') or a.effort in ('unknown','desconhecido'):
            raise SystemExit('Modelo e esforço exatos são obrigatórios')
        ROOT.mkdir(parents=True, exist_ok=True)
        p = ROOT / f'{dt.datetime.now(ZoneInfo('America/Sao_Paulo')):%Y-%m-%d-%H%M%S}-{os.getpid()}.json'
        save(p, {'created':now(), 'closed':None, 'session':SESSION, 'model':a.model, 'effort':a.effort, 'relay_stops':[], 'cited':[], 'tasks':{}})
        print(p); return
    if a.cmd == 'baseline':
        files = sorted(ROOT.glob('*.json'))[-a.last:]
        for f in files:
            d=json.loads(f.read_text()); tasks=d.get('tasks',{})
            print(f'{f.name}\t{d.get("model")}\t{d.get("effort")}\tissues={len(tasks)}\trelays={len(d.get("relay_stops",[]))}\tqa={sum(x.get("qa_rounds",0) for x in tasks.values())}\tci={sum(x.get("ci_attempts",0) for x in tasks.values())}')
        return
    mutate = a.cmd not in ('show',)
    p, data = load(a.file, mutate, getattr(a,'retomar_sessao',False))
    if a.cmd == 'task':
        key=str(a.issue)
        for other in ROOT.glob('*.json'):
            if other.resolve()!=p and key in json.loads(other.read_text()).get('tasks',{}):
                raise SystemExit(f'Issue já registrada em {other}; retome ou consolide antes')
        row=data['tasks'].setdefault(key, {'issue':a.issue})
        for k in ('status','pr','claim','base_sha','worktree','gate','ci','browser_proof','note','qa_rounds','ci_attempts','review_rounds','review_caught','worker_respawns'):
            v=getattr(a,k)
            if v is not None:
                if isinstance(v,int) and v<0: raise SystemExit('Contador negativo')
                row[k]=v
        row['updated']=now()
    elif a.cmd == 'relay': data['relay_stops'].append({'at':now(),'why':a.why})
    elif a.cmd == 'cite':
        if a.name not in data['cited']: data['cited'].append(a.name)
    elif a.cmd == 'close':
        if data['tasks']:
            if not a.semana: raise SystemExit('Fechamento exige --semana com relato narrativo')
            import subprocess
            subprocess.run(['python3',str(Path(__file__).with_name('semana.py')),'check','--lote',str(p),'--file',a.semana],check=True)
        data['closed']=now()
    if mutate: save(p,data)
    print(json.dumps(data,ensure_ascii=False,indent=2))
if __name__=='__main__': main()
