const botaoSairPasskey = document.getElementById('sair-passkey');
botaoSairPasskey.addEventListener('click', async () => {
  botaoSairPasskey.disabled = true;
  try {
    const resposta = await fetch('/api/passkey/sair', { method: 'POST' });
    if (!resposta.ok) throw new Error();
    location.replace('/entrar');
  } catch {
    const situacao = document.getElementById('situacao-saida');
    situacao.textContent = 'Não foi possível sair. Tente novamente.';
    situacao.hidden = false;
    botaoSairPasskey.disabled = false;
  }
});
