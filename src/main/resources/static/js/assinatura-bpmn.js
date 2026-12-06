(() => {
  const canais = { email: 'E-mail', whatsapp: 'WhatsApp', sms: 'SMS' };

  function etapas(envelope) {
    const signatarios = envelope.signatarios ?? [];
    const tentativas = [];
    const assinaturas = [];
    const recusas = [];
    let notificados = 0;
    for (const pessoa of signatarios) {
      let enviado = false;
      for (const evento of pessoa.historicos ?? []) {
        const entrega = /^convite_(enviado|nao_enviado)_(email|whatsapp|sms)$/.exec(evento.acao);
        if (entrega) {
          const aceito = entrega[1] === 'enviado';
          enviado ||= aceito;
          tentativas.push({
            pessoa: pessoa.nome,
            data: evento.criadoEm,
            descricao: `${canais[entrega[2]]}: ${aceito ? 'envio registrado' : 'falha no envio'}`
          });
        }
      }
      if (enviado) notificados++;
      if (pessoa.assinadoEm) {
        assinaturas.push({ pessoa: pessoa.nome, data: pessoa.assinadoEm, descricao: 'Assinatura confirmada' });
      }
      if (pessoa.recusadoEm) {
        recusas.push({ pessoa: pessoa.nome, data: pessoa.recusadoEm, descricao: 'Assinatura recusada' });
      }
    }
    if (envelope.empresaAssinouEm) {
      assinaturas.push({ pessoa: envelope.nomeEmpresa, data: envelope.empresaAssinouEm, descricao: 'Assinatura da empresa confirmada' });
    }
    const resumoNotificacoes = `${notificados} de ${signatarios.length} com envio registrado · ${tentativas.length} tentativa(s)`;
    const totalAssinados = signatarios.filter(pessoa => pessoa.assinadoEm).length;
    const conclusao = envelope.finalizadoEm ? [{ data: envelope.finalizadoEm, descricao: 'Documento finalizado' }] : [];
    const cancelamento = envelope.canceladoEm && envelope.status !== 'Recusado'
      ? [{ data: envelope.canceladoEm, descricao: 'Envelope cancelado' }] : [];
    return {
      inicio: { nome: 'Início', resumo: 'Envelope criado', eventos: [] },
      preparar: {
        nome: 'Preparar e criar envelope',
        resumo: envelope.nomeDocumento || envelope.nome || 'Envelope criado',
        eventos: envelope.responsavel ? [{ pessoa: envelope.responsavel, descricao: 'Responsável pelo envelope' }] : []
      },
      recusado: { nome: 'Recusa registrada', resumo: recusas[0]?.descricao, eventos: recusas },
      cancelado: { nome: 'Cancelado', resumo: cancelamento[0]?.descricao, eventos: cancelamento },
      notificar: { nome: 'Notificar signatários', resumo: tentativas.length ? resumoNotificacoes : '', eventos: tentativas },
      assinar: {
        nome: 'Coletar assinaturas',
        resumo: assinaturas.length ? `${totalAssinados} de ${signatarios.length} signatários assinaram` : '',
        eventos: assinaturas
      },
      finalizar: { nome: 'Finalizar envelope', resumo: conclusao[0]?.descricao, eventos: conclusao },
      fim: { nome: 'Concluído', resumo: conclusao[0]?.descricao, eventos: conclusao }
    };
  }

  function montar(destino, envelope) {
    const painel = document.createElement('section');
    painel.className = 'assinatura-bpmn';
    const titulo = document.createElement('h3');
    titulo.textContent = envelope.regraPublicacaoId ? 'Fluxo publicado da assinatura' : 'Fluxo de referência da assinatura';
    const diagrama = document.createElement('div');
    diagrama.className = 'assinatura-bpmn-diagrama';
    const resumo = document.createElement('p');
    resumo.setAttribute('role', 'status');
    resumo.textContent = 'Carregando diagrama...';
    const detalhes = document.createElement('ol');
    painel.append(titulo, diagrama, resumo, detalhes);
    destino.append(painel);

    const consulta = new AbortController();
    const visualizador = new window.BpmnJS({ container: diagrama });
    const dados = etapas(envelope);
    const formatarData = new Intl.DateTimeFormat('pt-BR', { dateStyle: 'short', timeStyle: 'medium' });
    const emOrdem = etapa => [...etapa.eventos].sort((a, b) => (a.data || '').localeCompare(b.data || ''));
    const horario = evento => {
      const data = evento?.data && new Date(evento.data);
      return data && Number.isFinite(data.getTime()) ? formatarData.format(data) : '';
    };
    const mostrarResumo = etapa => {
      const recente = emOrdem(etapa).at(-1);
      resumo.textContent = [
        `${etapa.nome}: ${etapa.resumo || 'Sem registro'}`, recente?.pessoa, horario(recente)
      ].filter(Boolean).join(' · ');
    };
    const mostrarDetalhes = etapa => {
      mostrarResumo(etapa);
      detalhes.replaceChildren();
      for (const evento of emOrdem(etapa)) {
        const linha = document.createElement('li');
        linha.textContent = [horario(evento), evento.pessoa, evento.descricao].filter(Boolean).join(' · ');
        detalhes.append(linha);
      }
    };

    async function carregar() {
      try {
        const endereco = envelope.regraPublicacaoId
          ? `/api/envelopes/${encodeURIComponent(envelope.identificador)}/bpmn`
          : '/js/processos/assinatura-referencia.bpmn';
        const resposta = await fetch(endereco, { signal: consulta.signal });
        if (!resposta.ok) throw new Error('Não foi possível abrir o diagrama.');
        const xml = await resposta.text();
        if (consulta.signal.aborted) return;
        await visualizador.importXML(xml);
        if (consulta.signal.aborted) return;
        const tela = visualizador.get('canvas');
        const elementos = visualizador.get('elementRegistry');
        tela.zoom('fit-viewport');
        for (const elemento of elementos.filter(item => item.businessObject?.$instanceOf('bpmn:FlowNode'))) {
          const id = elemento.id;
          const etapa = dados[id] || { nome: elemento.businessObject.name || id, eventos: [] };
          const no = elementos.getGraphics(elemento);
          if (!no) continue;
          tela.addMarker(id, etapa.resumo ? 'assinatura-bpmn-registrada' : 'assinatura-bpmn-sem-registro');
          no.setAttribute('tabindex', '0');
          no.setAttribute('role', 'button');
          no.setAttribute('aria-label', `${etapa.nome}: ${etapa.resumo || 'Sem registro'}`);
          no.addEventListener('mouseenter', () => mostrarResumo(etapa));
          no.addEventListener('focus', () => mostrarResumo(etapa));
          no.addEventListener('click', () => mostrarDetalhes(etapa));
          no.addEventListener('keydown', evento => {
            if (!['Enter', ' '].includes(evento.key)) return;
            evento.preventDefault();
            mostrarDetalhes(etapa);
          });
        }
        resumo.textContent = 'Selecione uma etapa para consultar o histórico.';
      } catch {
        if (!consulta.signal.aborted) resumo.textContent = 'Não foi possível abrir o diagrama. Consulte o histórico do envelope.';
      }
    }

    carregar();
    return {
      destruir() {
        consulta.abort();
        visualizador.destroy();
      }
    };
  }
  window.AssinaturaBpmn = Object.freeze({ montar });
})();
