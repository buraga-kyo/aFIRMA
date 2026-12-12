(() => {
  const formulario = document.getElementById('instalacao-form');
  const status = document.getElementById('instalacao-estado');
  const reiniciar = document.getElementById('instalacao-reiniciar');
  const resultado = document.getElementById('instalacao-resultado');
  const lista = document.getElementById('instalacao-servicos');
  const entrar = document.getElementById('instalacao-entrar');
  const cadastro = document.getElementById('cadastro');
  const android = document.getElementById('android');
  const senhas = document.getElementById('senhas');
  const avancar = document.getElementById('instalacao-avancar');
  const voltar = document.getElementById('instalacao-voltar');
  const navegacao = document.getElementById('instalacao-navegacao');
  const passos = navegacao.querySelectorAll('.modulo-wizard');
  const olho = senhas.querySelector('[data-visibilidade-senha]');
  const painelPasskey = document.getElementById('instalacao-passkey');
  const botaoPasskey = document.getElementById('instalacao-cadastrar-passkey');
  let servicosProntos = false;
  let concluida = false;
  let etapaAtual = 0;
  let pularAndroid = false;
  const pular = document.getElementById('instalacao-pular-android');
  const usuarioSms = document.getElementById('usuarioSms');
  const senhaSms = document.getElementById('senhaSms');
  const olhoSms = android.querySelector('[data-visibilidade-senha]');
  const enderecoSms = document.getElementById('instalacao-sms-endereco');
  const estadoCopia = document.getElementById('instalacao-sms-copia');

  const testarSms = document.getElementById('instalacao-testar-sms');
  const estadoTesteSms = document.getElementById('instalacao-sms-teste-estado');
  let alteracaoSms = 0;

  if (testarSms) {
    for (const campo of [usuarioSms, senhaSms]) {
      campo.addEventListener('input', () => {
        alteracaoSms++;
        estadoTesteSms.textContent = '';
      });
    }

    testarSms.addEventListener('click', async () => {
      const usuario = usuarioSms.value.trim();
      const senha = senhaSms.value;
      if (!usuario || !senha.trim()) {
        estadoTesteSms.textContent = 'Cole o Username e o Password exibidos no SMS Gateway.';
        (usuario ? senhaSms : usuarioSms).focus();
        return;
      }
      const tentativa = alteracaoSms;
      testarSms.disabled = true;
      estadoTesteSms.textContent = 'Testando a conexão com o SMS Gateway...';
      try {
        const resposta = await fetch('/api/instalacao/sms', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ usuarioSms: usuario, senhaSms: senha })
        });
        if (tentativa !== alteracaoSms) return;
        if (resposta.status === 429) {
          estadoTesteSms.textContent = 'Aguarde um momento antes de testar novamente.';
          return;
        }
        const retorno = await resposta.json();
        estadoTesteSms.textContent = retorno.mensagem || retorno.detail || 'Não foi possível confirmar a conexão.';
      } catch {
        if (tentativa === alteracaoSms) estadoTesteSms.textContent = 'Não foi possível testar a conexão. Tente novamente.';
      } finally {
        testarSms.disabled = false;
      }
    });
  }

  android.querySelectorAll('[data-copiar-sms]').forEach(botao => {
    botao.addEventListener('click', async () => {
      const campo = document.getElementById(botao.dataset.copiarSms);
      try {
        await navigator.clipboard.writeText(campo.value);
        estadoCopia.textContent = 'Copiado.';
      } catch {
        campo.focus();
        campo.select();
        estadoCopia.textContent = 'Texto selecionado. Use o comando de copiar do navegador.';
      }
    });
  });

  const abrirVinculo = document.getElementById('instalacao-abrir-vinculo-chatwoot');
  const vinculo = document.getElementById('instalacao-vinculo-chatwoot');
  const escolherOrganizacao = document.getElementById('chatwoot-organizacoes');
  const estadoVinculo = document.getElementById('chatwoot-vinculo-estado');
  const botaoVincular = vinculo.querySelector('button[type=submit]');
  let chatwootBloqueado = false;

  function fecharVinculo() {
    vinculo.hidden = true;
    vinculo.reset();
    estadoVinculo.textContent = '';
    escolherOrganizacao.hidden = true;
    vinculo.elements.organizacao.disabled = true;
    vinculo.elements.organizacao.replaceChildren();
    abrirVinculo.setAttribute('aria-expanded', 'false');
  }

  abrirVinculo.addEventListener('click', () => {
    vinculo.hidden = false;
    abrirVinculo.setAttribute('aria-expanded', 'true');
    vinculo.elements.email.focus();
  });

  document.getElementById('chatwoot-vinculo-cancelar').addEventListener('click', () => {
    fecharVinculo();
    abrirVinculo.focus();
  });

  vinculo.addEventListener('submit', async evento => {
    evento.preventDefault();
    const dados = Object.fromEntries(new FormData(vinculo));
    if (dados.organizacao) dados.organizacao = Number(dados.organizacao);
    const campos = vinculo.querySelector('fieldset');
    campos.disabled = botaoVincular.disabled = true;
    estadoVinculo.textContent = 'Confirmando acesso ao Chatwoot...';
    try {
      const resposta = await fetch('/api/instalacao/chatwoot', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(dados)
      });
      const retorno = await resposta.json();
      if (!resposta.ok) throw new Error(retorno.mensagem || retorno.detail || retorno.message || 'Não foi possível vincular a conta.');
      if (vinculo.hidden) return;
      if (retorno.situacao) {
        fecharVinculo();
        apresentar(retorno.situacao, false);
        return;
      }
      const seletor = vinculo.elements.organizacao;
      seletor.replaceChildren(new Option('Selecione uma organização', ''),
        ...retorno.organizacoes.map(organizacao => new Option(organizacao.nome, organizacao.id)));
      seletor.disabled = escolherOrganizacao.hidden = false;
      estadoVinculo.textContent = 'Escolha a organização que deseja vincular.';
      campos.disabled = false;
      seletor.focus();
    } catch (erro) {
      if (!vinculo.hidden) {
        estadoVinculo.textContent = erro.message;
        vinculo.elements.senha.value = '';
        vinculo.elements.organizacao.replaceChildren();
        escolherOrganizacao.hidden = vinculo.elements.organizacao.disabled = true;
      }
    } finally {
      campos.disabled = botaoVincular.disabled = false;
    }
  });

  const abrirReinicioChatwoot = document.getElementById('instalacao-reiniciar-chatwoot');
  const janelaReinicioChatwoot = document.getElementById('chatwoot-reinicio');
  const formularioReinicioChatwoot = document.getElementById('chatwoot-reinicio-form');
  const confirmacaoChatwoot = formularioReinicioChatwoot.elements.texto;
  const estadoReinicioChatwoot = document.getElementById('chatwoot-reinicio-estado');
  const apagarChatwoot = formularioReinicioChatwoot.querySelector('button[type=submit]');
  const cancelarReinicioChatwoot = document.getElementById('chatwoot-reinicio-cancelar');

  abrirReinicioChatwoot.addEventListener('click', () => {
    formularioReinicioChatwoot.reset();
    apagarChatwoot.disabled = true;
    estadoReinicioChatwoot.textContent = '';
    janelaReinicioChatwoot.showModal();
  });

  confirmacaoChatwoot.addEventListener('input', () => {
    apagarChatwoot.disabled = confirmacaoChatwoot.value !== 'APAGAR CHATWOOT';
  });

  cancelarReinicioChatwoot.addEventListener('click', () => janelaReinicioChatwoot.close());
  janelaReinicioChatwoot.addEventListener('cancel', evento => {
    if (confirmacaoChatwoot.disabled) evento.preventDefault();
  });

  formularioReinicioChatwoot.addEventListener('submit', async evento => {
    evento.preventDefault();
    if (confirmacaoChatwoot.value !== 'APAGAR CHATWOOT' || confirmacaoChatwoot.disabled) return;
    apagarChatwoot.disabled = cancelarReinicioChatwoot.disabled = confirmacaoChatwoot.disabled = true;
    estadoReinicioChatwoot.textContent = 'Apagando os dados do Chatwoot local...';
    try {
      const resposta = await fetch('/api/instalacao/chatwoot/reiniciar', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ texto: confirmacaoChatwoot.value })
      });
      const retorno = await resposta.json();
      if (!resposta.ok) throw new Error(retorno.mensagem || 'Não foi possível reiniciar o Chatwoot.');
      janelaReinicioChatwoot.close();
      fecharVinculo();
      apresentar(retorno, false);
      status.textContent = 'Chatwoot reiniciado. Informe a senha do guia para criar a nova conta.';
    } catch (erro) {
      estadoReinicioChatwoot.textContent = erro.message;
    } finally {
      apagarChatwoot.disabled = cancelarReinicioChatwoot.disabled = confirmacaoChatwoot.disabled = false;
    }
  });

  const whatsappQr = document.getElementById('instalacao-whatsapp-qr');
  const whatsappEstado = document.getElementById('instalacao-whatsapp-estado');
  const whatsappConectar = document.getElementById('instalacao-whatsapp-conectar');
  const whatsappPular = document.getElementById('instalacao-whatsapp-pular');
  let whatsappConectado = false;
  let consultaWhatsapp;
  let geracaoWhatsapp = 0;

  async function solicitarWhatsapp(acao) {
    const resposta = await fetch('/api/instalacao/whatsapp', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ acao })
    });
    const dados = await resposta.json();
    if (!resposta.ok) throw new Error(dados.mensagem || 'Não foi possível consultar o WhatsApp.');
    return dados;
  }

  function pararConsultaWhatsapp() {
    clearTimeout(consultaWhatsapp);
    geracaoWhatsapp++;
    whatsappQr.hidden = true;
    whatsappQr.removeAttribute('src');
    whatsappConectar.disabled = false;
  }

  async function consultarWhatsapp(acao, geracao) {
    whatsappConectar.disabled = true;
    try {
      const dados = await solicitarWhatsapp(acao);
      if (geracao !== geracaoWhatsapp) return;
      whatsappConectado = dados.estado === 'CONECTADO';
      whatsappQr.hidden = !dados.qr;
      if (dados.qr) {
        if (whatsappQr.getAttribute('src') !== dados.qr) whatsappQr.src = dados.qr;
      } else whatsappQr.removeAttribute('src');
      if (whatsappConectado) {
        whatsappEstado.textContent = 'WhatsApp conectado.';
        whatsappConectar.hidden = whatsappPular.hidden = true;
      } else if (dados.estado === 'CONECTANDO' || dados.estado === 'QR_PENDENTE') {
        whatsappEstado.textContent = dados.qr ? 'Leia o QR code com o WhatsApp.' : 'Aguardando o QR code...';
        consultaWhatsapp = setTimeout(() => consultarWhatsapp('ESTADO', geracao), 3000);
      } else {
        whatsappEstado.textContent = dados.erro || 'WhatsApp desconectado. Gere um novo QR code.';
        whatsappConectar.disabled = false;
      }
    } catch (erro) {
      if (geracao !== geracaoWhatsapp) return;
      whatsappEstado.textContent = erro.message;
      whatsappQr.hidden = true;
      whatsappConectar.disabled = false;
    }
  }

  whatsappConectar.addEventListener('click', () => {
    whatsappEstado.textContent = 'Aguardando o QR code...';
    consultarWhatsapp('CONECTAR', ++geracaoWhatsapp);
  });

  whatsappPular.addEventListener('click', () => {
    pararConsultaWhatsapp();
    whatsappConectado = false;
    whatsappEstado.textContent = 'WhatsApp não configurado.';
    solicitarWhatsapp('PULAR').catch(() => {});
  });

  const paineis = [cadastro.closest('section'), android.closest('section'), senhas.closest('section'), painelPasskey];

  function mostrarPasso(passo, navegar = true) {
    if (etapaAtual === 1 && passo !== 1) {
      pararConsultaWhatsapp();
      ocultarSenha(olhoSms);
    }
    etapaAtual = passo;
    abrirVinculo.hidden = passo !== 2 || !chatwootBloqueado;
    abrirReinicioChatwoot.hidden = abrirVinculo.hidden || abrirReinicioChatwoot.dataset.disponivel !== 'true';
    if (abrirVinculo.hidden) fecharVinculo();
    cadastro.disabled = passo !== 0;
    android.disabled = passo !== 1;
    senhas.disabled = passo !== 2;
    const painel = paineis[passo];
    painel.hidden = false;
    painel.querySelector('.etapa').append(status, entrar, reiniciar);
    avancar.hidden = passo === 3;
    botaoPasskey.hidden = passo !== 3;
    voltar.disabled = passo === 0;
    avancar.textContent = concluida ? 'ABRIR TRATOR →' : passo < 2 ? 'AVANÇAR →' : 'CONFIGURAR CONTAS →';
    passos.forEach((modulo, indice) => {
      modulo.classList.toggle('ativo', indice === passo);
      modulo.classList.toggle('inativo', indice !== passo);
      if (indice === passo) modulo.setAttribute('aria-current', 'step');
      else modulo.removeAttribute('aria-current');
    });
    if (navegar) {
      painel.focus({ preventScroll: true });
      painel.scrollIntoView({ block: 'start' });
    }
  }

  function ocultarSenha(botao = olho) {
    if (botao?.getAttribute('aria-pressed') === 'true') botao.click();
  }

  pular.addEventListener('click', () => {
    pularAndroid = true;
    if (senhaSms) {
      senhaSms.value = '';
      alteracaoSms++;
      estadoTesteSms.textContent = '';
    }
    mostrarPasso(2);
  });

  voltar.addEventListener('click', () => {
    ocultarSenha();
    const anterior = paineis.findLastIndex((painel, indice) => indice < etapaAtual && !painel.hidden);
    mostrarPasso(anterior);
  });
  const nomes = { firma: 'aFIRMA', docuseal: 'DocuSeal', chatwoot: 'Chatwoot', mathesar: 'Mathesar', maily: 'Maily', sms: 'SMS Gateway', whatsapp: 'WhatsApp' };

  function apresentar(dados, abertura) {
    if (dados.concluida && !abertura) {
      location.replace('/afirma/trator');
      return;
    }
    const cadastroGravado = !!dados.cadastro;
    servicosProntos = dados.servicosProntos;
    chatwootBloqueado = dados.etapas.some(etapa => etapa.servico === 'chatwoot' && etapa.estado === 'BLOQUEADO');
    concluida = dados.concluida;
    reiniciar.hidden = reiniciar.dataset.disponivel !== 'true' || !cadastroGravado;
    navegacao.hidden = false;
    resultado.hidden = !cadastroGravado;
    resultado.open = cadastroGravado && !dados.servicosProntos;
    const sms = dados.etapas.find(etapa => etapa.servico === 'sms');
    if (sms?.estado === 'DISPENSADO' || !enderecoSms) pularAndroid = true;
    if (sms?.estado === 'PRONTO' && usuarioSms) {
      usuarioSms.value = sms.identificador || '';
      senhaSms.value = '';
      senhaSms.required = false;
    }
    const smsBloqueado = sms?.estado === 'BLOQUEADO' && enderecoSms;
    const retomada = smsBloqueado ? 1 : 2;
    mostrarPasso(abertura ? 0 : servicosProntos ? 3 : retomada, !abertura);
    if (dados.cadastro) {
      for (const [nome, valor] of Object.entries(dados.cadastro)) {
        const campo = formulario.elements[nome];
        campo.value = valor;
        campo.readOnly = nome !== 'usuarioLogin' || dados.etapas.some(etapa => etapa.estado === 'PRONTO'
          && etapa.servico === 'mathesar');
      }
    }
    const etapas = dados.etapas.filter(etapa => etapa.servico !== 'firma'
      && (etapa.estado !== 'PENDENTE' || etapa.servico === 'chatwoot'));
    lista.replaceChildren(...etapas.map(etapa => {
      const item = document.createElement('li');
      const estado = { PRONTO: 'Pronto', PENDENTE: 'Aguardando cadastro', BLOQUEADO: 'Bloqueado', DISPENSADO: 'Não configurado' };
      const nome = document.createElement('strong');
      nome.textContent = nomes[etapa.servico];
      item.append(nome, ' · ' + estado[etapa.estado]);
      const descricao = etapa.motivo || (etapa.servico === 'chatwoot' && etapa.estado === 'PENDENTE'
        ? 'Informe a senha do guia e clique em Configurar contas.' : null);
      if (descricao) {
        const motivo = document.createElement('p');
        motivo.textContent = descricao;
        item.append(motivo);
      }
      if (lista.dataset[etapa.servico]) {
        const link = document.createElement('a');
        link.href = lista.dataset[etapa.servico];
        link.textContent = 'Abrir ' + nomes[etapa.servico];
        link.target = '_blank';
        link.rel = 'noopener';
        item.append(' ', link);
      }
      return item;
    }));
    status.textContent = !abertura && smsBloqueado ? sms.motivo : '';
  }

  async function executar(caminho, dados, abertura = false) {
    const voltarDesativado = voltar.disabled;
    avancar.disabled = voltar.disabled = reiniciar.disabled = true;
    status.textContent = 'Consultando a instalação...';
    try {
      const resposta = await fetch('/api/instalacao' + caminho, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(dados)
      });
      entrar.hidden = resposta.status !== 401;
      if (!entrar.hidden) {
        mostrarPasso(0, false);
        navegacao.hidden = true;
        reiniciar.hidden = true;
        status.textContent = 'Entre como administrador para continuar a instalação.';
        return;
      }
      const retorno = await resposta.json();
      if (!resposta.ok) throw new Error(retorno.mensagem || retorno.detail || retorno.message || 'A FIRMA recusou a operação.');
      voltar.disabled = voltarDesativado;
      apresentar(retorno, abertura);
    } catch (erro) {
      if (abertura) mostrarPasso(0, false);
      voltar.disabled = voltarDesativado;
      status.textContent = erro.message;
      if (!abertura && !concluida) reiniciar.hidden = reiniciar.dataset.disponivel !== 'true';
    } finally {
      avancar.disabled = reiniciar.disabled = false;
      ocultarSenha();
      formulario.elements.senha.value = '';
    }
  }

  async function enviarPasskey(caminho, dados) {
    const resposta = await fetch('/api/instalacao/passkey' + caminho, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(dados)
    });
    if (!resposta.ok) throw new Error('Não foi possível cadastrar a passkey. Tente novamente.');
    return resposta;
  }

  botaoPasskey.addEventListener('click', async () => {
    if (!window.PublicKeyCredential?.parseCreationOptionsFromJSON) {
      status.textContent = 'Abra a instalação em um navegador compatível com passkeys.';
      reiniciar.hidden = reiniciar.dataset.disponivel !== 'true';
      return;
    }
    botaoPasskey.disabled = true;
    status.textContent = 'Confirme o cadastro no Bitwarden.';
    try {
      const resposta = await enviarPasskey('/opcoes', {});
      const publicKey = PublicKeyCredential.parseCreationOptionsFromJSON(await resposta.json());
      const credencial = await navigator.credentials.create({ publicKey });
      await enviarPasskey('', { credential: credencial.toJSON(), label: 'Passkey da aFIRMA' });
      await executar('/estado', {});
    } catch (erro) {
      status.textContent = erro.name === 'NotAllowedError'
        ? 'Cadastro cancelado ou expirado. Tente novamente.' : erro.message;
      reiniciar.hidden = reiniciar.dataset.disponivel !== 'true';
    } finally {
      botaoPasskey.disabled = false;
    }
  });

  reiniciar.addEventListener('click', async () => {
    const confirmacao = 'Apagar todos os dados da FIRMA e dos serviços deste ambiente local e voltar ao início?';
    if (!window.confirm(confirmacao)) return;
    reiniciar.disabled = avancar.disabled = voltar.disabled = true;
    status.textContent = 'Limpando o ambiente local. A página vai reabrir quando os serviços voltarem.';
    try {
      const resposta = await fetch('/api/instalacao/reiniciar', { method: 'POST' });
      if (!resposta.ok) throw new Error('Não foi possível iniciar a limpeza do ambiente.');
      for (let tentativa = 0; tentativa < 100; tentativa++) {
        await new Promise(resolver => setTimeout(resolver, 3000));
        const consulta = await fetch('/api/instalacao/reiniciar?acao=estado', { method: 'POST' }).catch(() => null);
        if (!consulta?.ok) continue;
        const retorno = await consulta.json();
        if (retorno.estado === 'FALHOU') throw new Error('A limpeza falhou. Você pode tentar novamente.');
        if (retorno.estado === 'CONCLUIDO') {
          location.reload();
          return;
        }
      }
      throw new Error('O ambiente ainda não voltou. Aguarde e recarregue a página.');
    } catch (erro) {
      status.textContent = erro.message;
      reiniciar.disabled = avancar.disabled = false;
      voltar.disabled = etapaAtual === 0;
    }
  });

  executar('/estado', {}, true);
  formulario.addEventListener('submit', evento => {
    evento.preventDefault();
    if (etapaAtual === 0 && concluida) {
      location.replace('/afirma/trator');
      return;
    }
    if (etapaAtual === 0 && servicosProntos) {
      mostrarPasso(3);
      return;
    }
    if (etapaAtual < 2) {
      if (etapaAtual === 1) pularAndroid = !enderecoSms;
      mostrarPasso(etapaAtual + 1);
      return;
    }
    const dados = Object.fromEntries(new FormData(formulario));
    for (const campo of cadastro.querySelectorAll('input')) dados[campo.name] = campo.value;
    dados.pularAndroid = pularAndroid;
    if (!pularAndroid && usuarioSms) {
      dados.usuarioSms = usuarioSms.value;
      dados.senhaSms = senhaSms.value;
    }
    dados.whatsappConectado = whatsappConectado;
    executar('', dados);
  });
})();
