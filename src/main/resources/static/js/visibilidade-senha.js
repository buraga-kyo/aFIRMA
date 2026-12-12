for (const botao of document.querySelectorAll('[data-visibilidade-senha]')) {
  const campo = document.getElementById(botao.getAttribute('aria-controls'));

  function mostrar(visivel) {
    campo.type = visivel ? 'text' : 'password';
    botao.setAttribute('aria-pressed', String(visivel));
  }

  botao.hidden = false;
  botao.addEventListener('click', () => mostrar(campo.type === 'password'));
  campo.form?.addEventListener('reset', () => mostrar(false));
}
