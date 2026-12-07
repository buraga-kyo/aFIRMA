#!/usr/bin/env python3
"""Preenche e reconcilia propriedades de issues e PRs do aFIRMA."""
import argparse
import json
import time
from projeto import REPO, OWNER, NUMBER, PROJECT_TITLE, gh, project, field, items, issue, item_for

def milestone_names():
    return {x['title'] for x in gh('api', f'repos/{REPO}/milestones?state=all&per_page=100', json_out=True)}

def known_labels():
    return {x['name'] for x in gh('label','list','--repo',REPO,'--limit','1000','--json','name',json_out=True)}

def set_item_status(url, status):
    if not status: raise SystemExit('Issue sem status no Project')
    p=project(); f=field(); i=item_for(url)
    if i.get('status')==status: return
    option=next((o for o in f['options'] if o['name']==status),None)
    if option is None: raise SystemExit(f'Status desconhecido: {status}')
    gh('project','item-edit','--id',i['id'],'--project-id',p['id'],'--field-id',f['id'],'--single-select-option-id',option['id'])
    for attempt in range(3):
        if item_for(url).get('status')==status: return
        if attempt < 2: time.sleep(1)
    raise SystemExit('Status do PR inconclusivo; releia antes de repetir')

def ensure_item(url):
    for attempt in range(3):
        matches=[i for i in items() if i.get('content',{}).get('url')==url]
        if len(matches)>1: raise SystemExit('Item duplicado no Project')
        if matches: return matches[0]
        if attempt < 2: time.sleep(1)
    gh('project','item-add',NUMBER,'--owner',OWNER,'--url',url)
    for attempt in range(4):
        try: return item_for(url)
        except SystemExit:
            if attempt == 3: raise
            time.sleep(1)

def claim(a):
    project()
    i=issue(a.issue)
    try: previous_status=item_for(i['url']).get('status')
    except SystemExit: previous_status=None
    if a.label not in known_labels(): raise SystemExit(f'Label inexistente: {a.label}')
    if a.milestone not in milestone_names(): raise SystemExit(f'Milestone inexistente: {a.milestone}; escolha/crie antes de assumir')
    me=gh('api','user','--jq','.login')
    assignees={x['login'] for x in i['assignees']}
    if assignees and me not in assignees:
        raise SystemExit('Issue atribuída a outra pessoa; resolva a triagem antes de assumir')
    labels={x['name'] for x in i['labels']}
    current_milestone=i.get('milestone')
    if current_milestone and current_milestone['title'] != a.milestone:
        raise SystemExit('Issue já possui outro milestone; resolva a divergência antes de assumir')
    print(json.dumps({'issue':i['url'],'assignee':me,'label':a.label,'milestone':a.milestone,'project':PROJECT_TITLE,'status':'EM ANDAMENTO se A FAZER'},ensure_ascii=False))
    if not a.execute: return
    args=['issue','edit',str(a.issue),'--repo',REPO]
    if me not in assignees: args += ['--add-assignee',me]
    if a.label not in labels: args += ['--add-label',a.label]
    if not current_milestone or current_milestone['title']!=a.milestone: args += ['--milestone',a.milestone]
    if len(args)>5: gh(*args)
    ensure_item(i['url'])
    after=issue(a.issue)
    if me not in {x['login'] for x in after['assignees']} or a.label not in {x['name'] for x in after['labels']} or (after.get('milestone') or {}).get('title')!=a.milestone:
        raise SystemExit('Metadados da issue inconclusivos; releia antes de repetir')
    current_status=item_for(i['url']).get('status')
    if previous_status in (None, 'A FAZER') and current_status == 'A FAZER':
        set_item_status(i['url'],'EM ANDAMENTO')
    elif previous_status and previous_status != 'A FAZER' and current_status != previous_status:
        set_item_status(i['url'],previous_status)
    print('Issue assumida e verificada')

def pr_info(number):
    return gh('pr','view',str(number),'--repo',REPO,'--json','id,number,url,body,headRefName,assignees,labels,milestone,projectItems,closingIssuesReferences,baseRefName',json_out=True)

def sync_pr(a):
    project()
    i=issue(a.issue); pr=pr_info(a.pr)
    if pr['baseRefName']!='main': raise SystemExit('PR não aponta para main')
    if not pr['headRefName'].startswith(f'{a.issue}-') or f'Refs #{a.issue}' not in pr['body']:
        raise SystemExit('Branch e corpo do PR não identificam a issue')
    if not i['assignees'] or not i['labels'] or not i.get('milestone'):
        raise SystemExit('Issue sem assignee, label ou milestone; complete no início da tarefa')
    item=item_for(i['url']); milestone=i['milestone']['title']
    print(json.dumps({'pr':pr['url'],'issue':i['url'],'assignees':[x['login'] for x in i['assignees']],'labels':[x['name'] for x in i['labels']],'milestone':milestone,'project':PROJECT_TITLE,'status':item.get('status'),'development':'issue vinculada'},ensure_ascii=False))
    if not a.execute: return
    args=['pr','edit',str(a.pr),'--repo',REPO]
    pa={x['login'] for x in pr['assignees']}; pl={x['name'] for x in pr['labels']}
    for x in i['assignees']:
        if x['login'] not in pa: args += ['--add-assignee',x['login']]
    for x in i['labels']:
        if x['name'] not in pl: args += ['--add-label',x['name']]
    if not pr.get('milestone') or pr['milestone']['title']!=milestone: args += ['--milestone',milestone]
    if len(args)>5: gh(*args)
    ensure_item(pr['url'])
    set_item_status(pr['url'],item.get('status'))
    linked={x['number'] for x in pr.get('closingIssuesReferences',[])}
    if a.issue not in linked:
        q='mutation($issue:ID!,$prs:[ID!]!){addCloseIssueReferences(input:{issueId:$issue,pullRequestIds:$prs}){issue{id}}}'
        gh('api','graphql','-f',f'query={q}','-f',f'issue={i["id"]}','-f',f'prs[]={pr["id"]}')
    after=pr_info(a.pr)
    if not {x['login'] for x in i['assignees']} <= {x['login'] for x in after['assignees']} or not {x['name'] for x in i['labels']} <= {x['name'] for x in after['labels']} or (after.get('milestone') or {}).get('title')!=milestone or a.issue not in {x['number'] for x in after.get('closingIssuesReferences',[])}:
        raise SystemExit('Metadados ou Development inconclusivos; releia antes de repetir')
    if item_for(pr['url']).get('status')!=item.get('status'):
        raise SystemExit('Status do PR no Project diverge da issue')
    print('PR preenchido e verificado')

def main():
    p=argparse.ArgumentParser(); sub=p.add_subparsers(dest='cmd',required=True)
    c=sub.add_parser('claim'); c.add_argument('issue',type=int); c.add_argument('--label',required=True); c.add_argument('--milestone',required=True); c.add_argument('--execute',action='store_true')
    r=sub.add_parser('pr'); r.add_argument('issue',type=int); r.add_argument('pr',type=int); r.add_argument('--execute',action='store_true')
    a=p.parse_args(); (claim if a.cmd=='claim' else sync_pr)(a)
if __name__=='__main__': main()
