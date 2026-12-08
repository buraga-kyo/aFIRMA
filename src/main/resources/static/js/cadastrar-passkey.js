(() => {
  let convite = new URLSearchParams(location.hash.slice(1)).get('convite');
  if (!convite) return;
  history.replaceState(null, '', location.pathname);
  const botao = document.getElementById('cadastrar-passkey');
  const situacao = document.getElementById('situacao-passkey');
  const entrar = document.getElementById('entrar-passkey');

  function informar(texto) {
    situacao.textContent = texto;
    situacao.hidden = false;
  }

  async function enviar(caminho, dados) {
    const resposta = await fetch('/api/passkey/cadastro' + caminho, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(dados)
    });
    if (!resposta.ok) {
      if (resposta.status === 403) {
        convite = null;
        throw new Error('Convite inválido ou vencido. Solicite um novo cadastro.');
      }
      throw new Error('Não foi possível cadastrar a passkey. Tente novamente.');
    }
    return resposta;
  }

  if (!window.PublicKeyCredential?.parseCreationOptionsFromJSON) {
    informar('Abra o convite em um navegador compatível com passkeys.');
    return;
  }

  async function cadastrar() {
    entrar.disabled = true;
    botao.hidden = true;
    informar('Confirme o cadastro no Bitwarden.');
    try {
      const resposta = await enviar('/opcoes', { convite });
      const publicKey = PublicKeyCredential.parseCreationOptionsFromJSON(await resposta.json());
      const credencial = await navigator.credentials.create({ publicKey });
      await enviar('', { convite, credencial: { credential: credencial.toJSON(), label: 'Passkey da aFIRMA' } });
      convite = null;
      informar('Passkey cadastrada.');
    } catch (erro) {
      informar(erro.name === 'NotAllowedError' ? 'Cadastro cancelado ou expirado. Tente novamente.' : erro.message);
      botao.hidden = !convite;
    } finally {
      entrar.disabled = false;
    }
  }

  botao.addEventListener('click', cadastrar);
  cadastrar();
})();
