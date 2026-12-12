const exemplo = document.getElementById('exemplo-controles');
const campo = document.getElementById('exemplo-campo');

exemplo.addEventListener('submit', evento => {
  evento.preventDefault();
  FirmaMensagens.mostrar(`Campo selecionado: ${campo.value}.`, {
    id: 'guia-campo',
    tipo: 'info',
    duracao: 0,
  });
});

const wizard = document.getElementById('exemplo-wizard');
const etapas = wizard.querySelectorAll('section');
const indicadores = wizard.querySelectorAll('.modulo-wizard');
const voltar = document.getElementById('exemplo-voltar');
const avancar = document.getElementById('exemplo-avancar');
let etapa = 0;

function mostrarEtapa(indice) {
  etapa = indice;
  etapas.forEach((painel, posicao) => {
    const atual = posicao === etapa;
    if (atual) painel.hidden = false;
    indicadores[posicao].classList.toggle('ativo', atual);
    indicadores[posicao].classList.toggle('inativo', !atual);
    if (atual) indicadores[posicao].setAttribute('aria-current', 'step');
    else indicadores[posicao].removeAttribute('aria-current');
  });
  voltar.disabled = etapa === 0;
  avancar.textContent = etapa === etapas.length - 1 ? 'RECOMEÇAR' : 'AVANÇAR →';
  const painel = etapas[etapa];
  painel.querySelector('h3').focus({ preventScroll: true });
  painel.scrollIntoView({ block: 'start' });
}

voltar.addEventListener('click', () => mostrarEtapa(etapa - 1));
avancar.addEventListener('click', () => {
  if (etapa === etapas.length - 1) {
    etapas.forEach((painel, indice) => { painel.hidden = indice !== 0; });
    mostrarEtapa(0);
  } else {
    mostrarEtapa(etapa + 1);
  }
});
