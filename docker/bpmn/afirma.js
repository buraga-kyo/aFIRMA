export async function integrarRegra(modelador) {
  const id = new URLSearchParams(window.location.search).get('regra');
  const caminho = '/api/regras-negocio/' + encodeURIComponent(id);
  const ferramentas = document.querySelector('.buttons');
  const item = document.createElement('li');
  const salvar = document.createElement('button');
  const estado = document.createElement('span');
  estado.setAttribute('role', 'status');
  salvar.type = 'button';
  salvar.textContent = 'Salvar rascunho na FIRMA';
  salvar.disabled = true;
  item.append(salvar, ' ', estado);
  ferramentas.append(item);

  async function requisitar(opcoes) {
    const resposta = await fetch(caminho, { cache: 'no-store', ...opcoes });
    if (!resposta.ok) {
      const erro = await resposta.json().catch(() => ({}));
      throw new Error(erro.detail || (resposta.status === 401
        ? 'Entre na FIRMA para acessar a regra.'
        : 'A FIRMA recusou a operação (' + resposta.status + ').'));
    }
    return resposta.json();
  }

  let regra;
  try {
    regra = await requisitar();
    await modelador.importXML(regra.bpmn);
    document.getElementById('js-drop-zone').classList.add('with-diagram');
    modelador.get('canvas').zoom('fit-viewport');
    salvar.disabled = false;
    estado.textContent = regra.nome;
  } catch (erro) {
    estado.textContent = erro.message;
    return;
  }

  salvar.addEventListener('click', async () => {
    salvar.disabled = true;
    try {
      const { xml } = await modelador.saveXML({ format: true });
      regra = await requisitar({
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ revisao: regra.revisao, bpmn: xml })
      });
      estado.textContent = 'Rascunho salvo na FIRMA.';
    } catch (erro) {
      estado.textContent = erro.message;
    } finally {
      salvar.disabled = false;
    }
  });
}
