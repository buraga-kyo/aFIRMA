#!/usr/bin/env python3
"""Testes offline das decisões que precedem escrita no GitHub."""
import sys
import tempfile
import unittest
from pathlib import Path
from types import SimpleNamespace
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'scripts'))
import projeto
import publicar
import metadados

URL = 'https://github.com/buraga-kyo/aFIRMA/issues/123'

class ProjetoTests(unittest.TestCase):
    def test_create_dry_run_does_not_write(self):
        with tempfile.TemporaryDirectory() as tmp:
            body=Path(tmp,'issue.md'); body.write_text('## Objetivo\nEntrega observável\n')
            args=SimpleNamespace(title='Nova função observável',body_file=str(body),assignee='@me',label='enhancement',milestone='Primeira entrega de assinatura digital',dry_run=True)
            def consultar(*cmd, **kwargs):
                if cmd[:2] == ('label','list'): return [{'name':'enhancement'}]
                if cmd[0] == 'api': return [{'title':'Primeira entrega de assinatura digital'}]
                return []
            with patch.object(projeto,'project',return_value={'id':'project'}), patch.object(projeto,'gh',side_effect=consultar) as gh:
                projeto.do_create(args)
                self.assertEqual(gh.call_count,3)
                self.assertEqual(gh.call_args.args[:2],('issue','list'))

    def test_ensure_recovers_missing_project_link(self):
        args=SimpleNamespace(number=123,dry_run=False)
        with patch.object(projeto,'project',return_value={}), patch.object(projeto,'issue',return_value={'url':URL}), patch.object(projeto,'items',return_value=[]), patch.object(projeto,'item_for',return_value={'id':'item'}), patch.object(projeto,'gh',return_value='') as gh:
            projeto.do_ensure(args)
            self.assertEqual(gh.call_args.args[:3],('project','item-add','6'))

    def test_move_rejects_inconclusive_write(self):
        args=SimpleNamespace(number=123,to='EM REVISÃO',dry_run=False)
        status={'id':'field','options':[{'name':'EM REVISÃO','id':'option'}]}
        with patch.object(projeto,'project',return_value={'id':'project'}), patch.object(projeto,'field',return_value=status), patch.object(projeto,'issue',return_value={'url':URL}), patch.object(projeto,'item_for',side_effect=[{'id':'item','status':'EM ANDAMENTO'}]*4), patch.object(projeto,'gh',return_value=''), patch.object(projeto.time,'sleep'):
            with self.assertRaisesRegex(SystemExit,'inconclusiva'):
                projeto.do_move(args)

class PublicacaoTests(unittest.TestCase):
    def test_duplicate_comment_is_not_reposted(self):
        with tempfile.TemporaryDirectory() as tmp:
            body=Path(tmp,'comment.md'); body.write_text('Entrega aprovada.\n')
            prior={'body':'Entrega aprovada.','html_url':'https://github.com/comment/1'}
            with patch.object(publicar,'issue',return_value={'url':URL}), patch.object(publicar,'comments',return_value=[prior]), patch.object(publicar,'gh') as gh:
                publicar.comment(123,str(body),True)
                gh.assert_not_called()

    def test_publish_rejects_unmerged_pr_before_comment(self):
        with tempfile.TemporaryDirectory() as tmp:
            body=Path(tmp,'comment.md'); body.write_text('Entrega.\n')
            fake=SimpleNamespace(returncode=3,stderr='PR não mergeado',stdout='')
            args=SimpleNamespace(number=123,pr=7,body_file=str(body),execute=True)
            with patch.object(publicar,'issue',return_value={'url':URL}), patch.object(publicar,'item_for',return_value={'id':'item'}), patch.object(publicar.subprocess,'run',return_value=fake), patch.object(publicar,'comment') as comment:
                with self.assertRaisesRegex(SystemExit,'PR não mergeado'):
                    publicar.publish(args)
                comment.assert_not_called()

class MetadadosTests(unittest.TestCase):
    def test_project_item_propagation_does_not_add_duplicate(self):
        item={'id':'pr-item','content':{'url':'https://github.com/buraga-kyo/aFIRMA/pull/240'}}
        with patch.object(metadados,'items',side_effect=[[],[],[item]]), patch.object(metadados.time,'sleep'), patch.object(metadados,'gh') as gh:
            self.assertEqual(metadados.ensure_item(item['content']['url']),item)
            gh.assert_not_called()

    def test_claim_preserves_advanced_project_status(self):
        args=SimpleNamespace(issue=123,label='enhancement',milestone='Entrega de teste',execute=True)
        issue={'url':URL,'assignees':[{'login':'buraga-kyo'}],'labels':[{'name':'enhancement'}],'milestone':{'title':'Entrega de teste'}}
        statuses=[{'status':'EM REVISÃO'},{'status':'EM ANDAMENTO'}]
        with patch.object(metadados,'project'), patch.object(metadados,'issue',return_value=issue), patch.object(metadados,'item_for',side_effect=statuses), patch.object(metadados,'known_labels',return_value={'enhancement'}), patch.object(metadados,'milestone_names',return_value={'Entrega de teste'}), patch.object(metadados,'gh',return_value='buraga-kyo'), patch.object(metadados,'ensure_item'), patch.object(metadados,'set_item_status') as move:
            metadados.claim(args)
            move.assert_called_once_with(URL,'EM REVISÃO')

if __name__ == '__main__': unittest.main()
