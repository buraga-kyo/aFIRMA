(() => {
  const registros = document.getElementById('registros-global').content;
  const dados = [...registros.querySelectorAll('[data-id]')].map(linha => ({ ...linha.dataset }));

  FirmaTrator.montar({
    elemento: '#tabela-global',
    rotulo: 'Registros da GLOBAL',
    storageId: 'firma-global',
    dados,
    colunas: [
      { id: 'nome', nome: 'Nome' },
      { id: 'sobrenome', nome: 'Sobrenome' },
      { id: 'email', nome: 'E-mail' },
      { id: 'usuario', nome: 'Usuário' }
    ],
    recursos: { acoes: false, detalhes: false },
    templates: { comandos: '#comandos-global', rodape: '#rodape-global' }
  });
  FirmaTrator.configurarLargura(document.getElementById('pagina-global'),
    document.getElementById('alternar-largura'), 'firma-global-largura');
})();
