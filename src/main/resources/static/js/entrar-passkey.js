{
  const botao = document.getElementById('entrar-passkey');
  const situacao = document.getElementById('situacao-login');

  function informar(texto) {
    situacao.textContent = texto;
    situacao.hidden = false;
  }

  if (!window.PublicKeyCredential?.parseRequestOptionsFromJSON) {
    botao.disabled = true;
    informar('Abra a aFIRMA em um navegador compatível com passkeys.');
  }

  botao.addEventListener('click', async () => {
    botao.disabled = true;
    situacao.hidden = true;
    try {
      const opcoes = await fetch('/api/passkey/login/opcoes', { method: 'POST' });
      if (!opcoes.ok) throw new Error('O login por passkey está indisponível neste endereço.');
      const publicKey = PublicKeyCredential.parseRequestOptionsFromJSON(await opcoes.json());
      const credencial = await navigator.credentials.get({ publicKey });
      const resposta = await fetch('/api/passkey/login', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(credencial.toJSON())
      });
      if (!resposta.ok) throw new Error('Passkey recusada. Tente novamente.');
      if (botao.dataset.continuar === 'true') {
        location.replace('/afirma/trator');
        return;
      }
      informar('Sessão iniciada.');
    } catch (erro) {
      informar(erro.name === 'NotAllowedError' ? 'Acesso cancelado ou passkey indisponível. Confira seu cofre.' : erro.message);
    } finally {
      botao.disabled = false;
    }
  });
}

{
  const formulario = document.getElementById('solicitar-passkey');
  const situacao = document.getElementById('situacao-convite');
  formulario.addEventListener('submit', async evento => {
    evento.preventDefault();
    const botao = formulario.querySelector('button');
    botao.disabled = true;
    situacao.hidden = true;
    try {
      const resposta = await fetch('/api/passkey/cadastro/convite', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email: document.getElementById('email-passkey').value.trim() })
      });
      if (!resposta.ok) throw new Error('Não foi possível solicitar o convite. Tente novamente.');
      situacao.textContent = 'Pedido recebido. Se esta for sua primeira passkey, confira seu e-mail para continuar. Se você já cadastrou uma passkey, use Entrar.';
    } catch (erro) {
      situacao.textContent = erro.message;
    } finally {
      situacao.hidden = false;
      botao.disabled = false;
    }
  });
}
