(() => {
  const requisitar = window.fetch.bind(window);
  let expiraEm = 0;
  let temporizador;
  let confirmacao;
  function ativa() { return expiraEm > Date.now(); }
  function redirecionar() {
    expiraEm = 0;
    clearTimeout(temporizador);
    document.dispatchEvent(new CustomEvent('firma:desconectado'));
    location.replace('/entrar');
  }
  async function desconectar() {
    const resposta = await requisitar('/api/passkey/sair', { method: 'POST' });
    if (resposta.ok) redirecionar();
  }
  window.acessoFirma = Object.freeze({ ativa, desconectar, passkey: true });
  for (const chave of ['afirma-acesso-compartilhado', 'assineai-token', 'assineai-chave', 'chat-token', 'chat-chave']) {
    try { localStorage.removeItem(chave); } catch {}
  }
  window.fetch = (recurso, opcoes = {}) => {
    const endereco = new URL(recurso instanceof Request ? recurso.url : recurso, location.href);
    if (endereco.origin !== location.origin || !endereco.pathname.startsWith('/api/')) return requisitar(recurso, opcoes);
    const cabecalhos = new Headers(opcoes.headers || (recurso instanceof Request ? recurso.headers : undefined));
    if (/^Bearer(?:\s+(?:null|undefined))?$/i.test(cabecalhos.get('Authorization') || '')) cabecalhos.delete('Authorization');
    if (cabecalhos.get('X-API-Key') === '') cabecalhos.delete('X-API-Key');
    return requisitar(recurso, { ...opcoes, headers: cabecalhos }).then(resposta => {
      if (resposta.status === 401 && !endereco.pathname.startsWith('/api/convites/') && location.pathname !== '/') {
        confirmarSessao().catch(() => {});
      }
      return resposta;
    });
  };
  async function confirmar() {
    const resposta = await requisitar('/api/passkey/sessao', { cache: 'no-store' });
    if (resposta.status === 401) { redirecionar(); return; }
    if (!resposta.ok) return;
    const anterior = expiraEm;
    ({ expiraEm } = await resposta.json());
    clearTimeout(temporizador);
    temporizador = setTimeout(redirecionar, Math.max(0, expiraEm - Date.now()));
    if (anterior !== expiraEm) document.dispatchEvent(new CustomEvent('firma:acesso-conectado'));
  }
  function confirmarSessao() {
    if (!confirmacao) confirmacao = confirmar().finally(() => { confirmacao = null; });
    return confirmacao;
  }
  if (location.pathname !== '/') {
    document.addEventListener('DOMContentLoaded', () => {
      const comandos = document.querySelector('.lista-toolbar .toolbar-grupo');
      const navegacao = document.querySelector('main > .trator-firma');
      const sair = document.createElement('button');
      sair.type = 'button';
      sair.className = comandos ? 'acao' : navegacao ? 'trator-aba' : 'botao-carteira';
      sair.id = 'sair-passkey';
      sair.textContent = 'Sair';
      sair.onclick = desconectar;
      const destino = comandos || navegacao || document.querySelector('[data-acoes-sessao]');
      if (destino) destino.append(sair);
      else (document.querySelector('header, main') || document.body).prepend(sair);
      confirmarSessao().catch(() => {});
    }, { once: true });
    window.addEventListener('pageshow', evento => { if (evento.persisted) confirmarSessao().catch(() => {}); });
  }
})();
