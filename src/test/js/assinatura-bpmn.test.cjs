const { test } = require('node:test');
const assert = require('node:assert/strict');
const { readFileSync } = require('node:fs');
const { join } = require('node:path');
const { runInNewContext } = require('node:vm');

const scripts = join(__dirname, '../../main/resources/static/js');
const codigo = readFileSync(join(scripts, 'assinatura-bpmn.js'), 'utf8');
const xml = readFileSync(join(scripts, 'processos/assinatura-referencia.bpmn'), 'utf8');

function simular(envelope, resposta = { ok: true, text: async () => xml }) {
  function no() {
    return {
      filhos: [],
      eventos: {},
      atributos: {},
      append(...filhos) { this.filhos.push(...filhos); },
      replaceChildren() { this.filhos.length = 0; },
      setAttribute(nome, valor) { this.atributos[nome] = valor; },
      addEventListener(nome, evento) { this.eventos[nome] = evento; }
    };
  }
  const graficos = new Map();
  const marcadores = new Map();
  const destino = no();
  let sinal;
  let destruido = false;
  const window = {
    BpmnJS: class {
      async importXML(modelo) {
        assert.equal(modelo, xml);
        for (const resultado of modelo.matchAll(/<bpmndi:BPMNShape [^>]*bpmnElement="([^"]+)"/g)) {
          graficos.set(resultado[1], no());
        }
      }
      get(servico) {
        if (servico === 'canvas') return { zoom() {}, addMarker: (id, classe) => marcadores.set(id, classe) };
        return {
          filter: filtro => Array.from(graficos.keys(), id => ({
            id, businessObject: { $instanceOf: () => true }
          })).filter(filtro),
          getGraphics: elemento => graficos.get(elemento.id)
        };
      }
      destroy() { destruido = true; }
    }
  };
  runInNewContext(codigo, {
    window, document: { createElement: no }, AbortController,
    fetch: async (url, opcoes) => {
      assert.equal(url, envelope.regraPublicacaoId
        ? `/api/envelopes/${envelope.identificador}/bpmn`
        : '/js/processos/assinatura-referencia.bpmn');
      sinal = opcoes.signal;
      return resposta;
    }
  });
  const instancia = window.AssinaturaBpmn.montar(destino, envelope);
  const [, , resumo, detalhes] = destino.filhos[0].filhos;
  return {
    graficos, marcadores, resumo, detalhes,
    fechar() {
      instancia.destruir();
      assert.equal(sinal.aborted, true);
      assert.equal(destruido, true);
    }
  };
}

test('agrupa reenvios, mantém a ordem e omite dados fora do acompanhamento', async () => {
  const tela = simular({
    signatarios: [{
      nome: 'Pessoa A',
      token: 'não exibir',
      historicos: [
        { acao: 'convite_enviado_email', criadoEm: '2026-01-01T10:10:00Z' },
        { acao: 'convite_nao_enviado_email', criadoEm: '2026-01-01T10:00:00Z', enderecoIp: '192.0.2.9' }
      ]
    }, { nome: 'Pessoa B' }]
  });
  await new Promise(resolve => setImmediate(resolve));
  const notificacao = tela.graficos.get('notificar');
  notificacao.eventos.focus();
  assert.match(tela.resumo.textContent, /1 de 2 com envio registrado.*2 tentativa/);
  notificacao.eventos.keydown({ key: 'Enter', preventDefault() {} });
  const linhas = tela.detalhes.filhos.map(linha => linha.textContent);
  assert.equal(linhas.length, 2);
  assert.match(linhas[0], /Pessoa A · E-mail: falha no envio/);
  assert.match(linhas[1], /Pessoa A · E-mail: envio registrado/);
  assert.doesNotMatch(linhas.join(' '), /não exibir|192\.0\.2\.9/);
  assert.equal(tela.marcadores.get('finalizar'), 'assinatura-bpmn-sem-registro');
  tela.fechar();
});

test('destaca recusa e cancelamento apenas quando registrados', async () => {
  const tela = simular({
    canceladoEm: '2026-01-01T10:10:00Z',
    signatarios: [{ nome: 'Pessoa A', recusadoEm: '2026-01-01T10:00:00Z' }]
  });
  await new Promise(resolve => setImmediate(resolve));
  assert.equal(tela.marcadores.get('recusado'), 'assinatura-bpmn-registrada');
  assert.equal(tela.marcadores.get('cancelado'), 'assinatura-bpmn-registrada');
  assert.equal(tela.marcadores.get('fim'), 'assinatura-bpmn-sem-registro');
  tela.fechar();
});

test('orienta a consultar o histórico se o BPMN estiver indisponível', async () => {
  const tela = simular({}, { ok: false });
  await new Promise(resolve => setImmediate(resolve));
  assert.match(tela.resumo.textContent, /Consulte o histórico do envelope/);
  tela.fechar();
});

test('consulta o BPMN publicado pelo identificador do envelope', async () => {
  const tela = simular({ regraPublicacaoId: 'publicacao', identificador: 'envelope' });
  await new Promise(resolve => setImmediate(resolve));
  assert.match(tela.resumo.textContent, /Selecione uma etapa/);
  tela.fechar();
});
