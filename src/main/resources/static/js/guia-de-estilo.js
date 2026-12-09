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
