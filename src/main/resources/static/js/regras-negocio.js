(() => {
  const porId = id => document.getElementById(id);
  const endereco = '/api/regras-negocio';
  const editor = porId('regra-editor');
  const nova = porId('regra-nova');
  const estado = porId('regra-estado');
  const vinculo = porId('regra-vinculo');
  const descricao = porId('regra-etapa-descricao');
  const salvar = porId('regra-salvar');
  const publicar = porId('regra-publicar');
  let modelo;
  let regra;
  let etapa;
  let geracao = 0;

  function aviso(texto, erro = false) {
    window.FirmaMensagens.mostrar(texto, { id: 'regras-negocio', tipo: erro ? 'erro' : 'sucesso' });
  }

  async function requisitar(caminho, metodo = 'GET', dados) {
    const resposta = await fetch(endereco + caminho, {
      method: metodo,
      cache: 'no-store',
      ...(dados && { headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(dados) })
    });
    const retorno = await resposta.json().catch(() => ({}));
    if (!resposta.ok) throw new Error(retorno.mensagem || retorno.detail || retorno.message || `Falha na consulta (${resposta.status}).`);
    return retorno;
  }

  async function abrir(id) {
    const atual = ++geracao;
    descricao.textContent = '';
    descricao.hidden = true;
    editor.showModal();
    estado.textContent = 'Carregando o diagrama...';
    try {
      const rascunho = await requisitar('/' + id);
      if (atual !== geracao) return;
      regra = rascunho;
      porId('regra-editor-titulo').textContent = regra.nome;
      const instancia = new window.BpmnJS({ container: porId('regra-diagrama'), keyboard: { bindTo: editor } });
      modelo = instancia;
      await instancia.importXML(regra.bpmn);
      if (atual !== geracao) return;
      instancia.get('canvas').zoom('fit-viewport');
      instancia.on('selection.changed', ({ newSelection }) => {
        etapa = newSelection[0];
        descricao.textContent = (etapa?.businessObject?.documentation || [])
          .map(documento => documento.text).filter(Boolean).join(' ');
        descricao.hidden = !descricao.textContent;
        vinculo.disabled = !etapa?.businessObject?.$instanceOf('bpmn:FlowNode');
        vinculo.value = Array.from(vinculo.options).some(opcao => opcao.value === etapa?.id) ? etapa.id : '';
      });
      salvar.disabled = publicar.disabled = false;
      estado.textContent = '';
    } catch (erro) {
      if (atual === geracao) estado.textContent = erro.message;
    }
  }

  vinculo.addEventListener('change', () => {
    if (!etapa || !vinculo.value || etapa.id === vinculo.value) return;
    if (modelo.get('elementRegistry').get(vinculo.value)) {
      estado.textContent = 'Esse vínculo já está em uso no diagrama.';
      vinculo.value = '';
      return;
    }
    modelo.get('modeling').updateProperties(etapa, { id: vinculo.value });
    estado.textContent = '';
  });

  async function gravar(publicacao) {
    const atual = geracao;
    salvar.disabled = publicar.disabled = true;
    try {
      const { xml } = await modelo.saveXML({ format: true });
      if (atual !== geracao) return;
      const rascunho = await requisitar('/' + regra.id, 'PUT', { bpmn: xml, revisao: regra.revisao });
      if (atual !== geracao) return;
      regra = rascunho;
      estado.textContent = 'Rascunho salvo.';
      if (publicacao) {
        const resultado = await requisitar('/' + regra.id + '/publicar', 'POST', { revisao: regra.revisao });
        if (atual !== geracao) return;
        estado.textContent = `Versão ${resultado.versao} publicada.`;
      }
      await trator.carregar();
    } catch (erro) {
      if (atual === geracao) estado.textContent = erro.message;
    } finally {
      if (atual === geracao) salvar.disabled = publicar.disabled = false;
    }
  }

  const trator = FirmaTrator.montar({
    elemento: '#regras-tabela',
    rotulo: 'Regras de Negócio',
    storageId: 'trator-regras-negocio',
    endpoint: endereco,
    recursos: { buscaIA: false, detalhes: false, selecao: false },
    templates: { comandos: '#regras-comandos', abasFinais: '#regras-abas', rodape: '#regras-rodape' },
    textos: { vazio: 'Entre na aFIRMA para carregar as regras.' },
    colunas: [
      { id: 'nome', nome: 'REGRA', largura: 300 },
      { id: 'versao', nome: 'VERSÃO PUBLICADA', valor: item => item.versao ?? 'Rascunho' },
      { id: 'publicadoEm', nome: 'PUBLICADA EM', tipo: 'data' },
      { id: 'publicadoPor', nome: 'PUBLICADA POR' }
    ],
    renderAcoes(item, destino) {
      const abrirRegra = document.createElement('button');
      abrirRegra.type = 'button';
      abrirRegra.className = 'acao';
      abrirRegra.textContent = 'Abrir BPMN';
      abrirRegra.addEventListener('click', () => abrir(item.id));
      destino.append(abrirRegra);
      if (porId('regras-tabela').dataset.modelador === 'true') {
        const abrirModelador = document.createElement('a');
        abrirModelador.className = 'acao';
        abrirModelador.textContent = 'Editar no bpmn-js';
        abrirModelador.href = '/integracoes/bpmn/?regra=' + encodeURIComponent(item.id);
        destino.append(abrirModelador);
      }
    },
    toast: aviso
  });

  salvar.addEventListener('click', () => gravar(false));
  publicar.addEventListener('click', () => gravar(true));
  editor.addEventListener('close', () => {
    geracao++;
    modelo?.destroy();
    modelo = regra = etapa = undefined;
    vinculo.value = '';
    vinculo.disabled = salvar.disabled = publicar.disabled = true;
  });

  porId('regras-nova').addEventListener('click', () => {
    if (window.acessoFirma.ativa()) nova.showModal();
    else aviso('Entre na aFIRMA para criar uma regra.', true);
  });
  nova.querySelector('form').addEventListener('submit', async evento => {
    evento.preventDefault();
    const formulario = evento.currentTarget;
    const botao = formulario.querySelector('[type="submit"]');
    botao.disabled = true;
    try {
      const dados = await requisitar('', 'POST', { nome: new FormData(formulario).get('nome') });
      formulario.reset();
      nova.close();
      await trator.carregar();
      if (window.acessoFirma.ativa()) await abrir(dados.id);
    } catch (erro) { aviso(erro.message, true); }
    finally { botao.disabled = false; }
  });
  for (const dialogo of [editor, nova]) {
    dialogo.querySelector('[data-fechar]').addEventListener('click', () => dialogo.close());
  }
  document.addEventListener('firma:acesso-conectado', () => trator.carregar());
  document.addEventListener('firma:desconectado', () => {
    editor.close();
    nova.close();
    trator.limparDados();
  });
  if (window.acessoFirma.ativa()) trator.carregar();
})();
