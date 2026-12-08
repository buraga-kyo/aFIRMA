# Trator daFIRMA

O Trator é a interface compartilhada para trabalhar com registros da aFIRMA. Ele reúne navegação, comandos, tabela e rodapé. A referência é o Trator de assinaturas em `/afirma/trator`. A identidade visual está em [DESIGN.md](DESIGN.md).

## Como usar

O acesso por passkey pode ser ativado no piloto. Abra **ENTRAR** na página inicial e autentique com a passkey cadastrada. A sessão dura até 24 horas. No piloto, a origem dos registros permanece disponível e a área de credenciais sai do rodapé.

1. Fora do piloto, abra `/afirma/trator`. Preencha a chave e o token no rodapé e clique em **Conectar**. No ambiente local, use **Credenciais de teste** quando disponível. Alterar as credenciais limpa os registros e exige nova conexão.
2. Use os menus dos cabeçalhos para filtrar, ordenar e salvar filtros. Use **Colunas** para escolher o que aparece ou restaurar a configuração. Ajuste a largura pelas alças e a ordem pelo menu do cabeçalho.
3. Selecione registros pelos checkboxes e confira a contagem no rodapé. As operações individuais ficam na coluna **Ações**. Os comandos da tela, como **+ Assinatura**, **Exportar** e **Importar**, ficam na faixa superior.
4. Use **ÁREA** para navegar e **Sementes** para mudar a quantidade de linhas por página. O controle de largura alterna entre tela inteira, 80% e conteúdo centralizado.
5. Quando a busca do **Burro de Carga** estiver disponível, descreva o que procura, confira a prévia e aplique o plano.

## Como montar

`FirmaTrator.montar(configuração)` retorna uma instância de `FirmaTabela` com a estrutura do Trator. A tela fornece as colunas, os dados, os comandos e as regras de negócio.

Carregue os estilos e scripts antes do código que monta a tabela. Coloque o destino no corpo da página.

```html
<link rel="stylesheet" href="/css/assinatura.css">
<link rel="stylesheet" href="/css/tabela-core.css">
<link rel="stylesheet" href="/css/documentos-assinatura.css">
<link rel="stylesheet" href="/css/trator-firma.css">
<script src="/js/tabela-core.js" defer></script>
<script src="/js/trator-firma.js" defer></script>
<script src="/js/meu-trator.js" defer></script>
<div id="meu-trator"></div>
```

```javascript
// meu-trator.js
const trator = FirmaTrator.montar({
  elemento: '#meu-trator',
  rotulo: 'Registros',
  storageId: 'meu-trator',
  colunas: [{ id: 'nome', nome: 'Nome' }],
  dados: [{ id: 1, nome: 'Primeiro registro' }],
  recursos: { acoes: false }
});
```

Use IDs únicos para as colunas. Os nomes `selecao` e `acoes` são reservados. A seleção usa o `id` de cada registro. Para outra chave, informe `chaveLinha`. Use uma `storageId` própria para cada layout persistido e chame `destruir()` antes de remontar no mesmo destino.

### Dados e ações

| Necessidade | Configuração |
| --- | --- |
| Dados locais | Passe `dados` ou use `definirDados(itens)` para substituir a lista. |
| Consulta remota | Passe `endpoint` e chame `await trator.carregar()`. No modo local, a resposta é um array. Use `carregarDados` para uma consulta própria ou `mapearResposta` para adaptar o retorno. |
| Paginação remota | Use `modo: 'servidor'`. O GET padrão envia `pagina` (a partir de 1), `tamanho`, `ordem` e `filtros`. Retorne `{ itens, total }` com os registros da página e o total após os filtros. |
| Acesso | Forneça cabeçalhos dinâmicos com `credenciais()`. Chame `carregar()` após validar o acesso e `limparDados()` ao desconectar. O servidor aplica a autorização. |
| Ações por linha | Implemente `renderAcoes(item, celula, estado, render, api, instancia)`. Para comandos em lote, use `obterSelecionados()`. |
| Edição | Passe `salvar(item, alteracoes, instancia)`. Marque as colunas somente de leitura com `editavel: false`. |
| Busca | No modo local, use `interpretarBusca` ou `buscaEndpoint`. No modo servidor, implemente `buscarNoServidor` para usar o campo de busca compartilhado. |

### Comandos, abas e rodapé

Informe os seletores dos elementos `<template>` em `templates`. O Trator clona o conteúdo para a instância.

```javascript
templates: {
  comandos: '#tabela-comandos',
  abasFinais: '#tabela-telas',
  rodape: '#tabela-rodape'
}
```

Para conteúdo dinâmico, use `slots` com um nó ou uma função `(destino, instancia)`. Um slot explícito tem precedência sobre o template de mesmo nome. Para o seletor de largura, use `FirmaTrator.configurarLargura(conteudoPrincipal, botao, storageId)`.

## Código de referência

- [Montagem do Trator](src/main/resources/static/js/trator-firma.js) e [núcleo da tabela](src/main/resources/static/js/tabela-core.js).
- [Template de referência](src/main/resources/templates/paginas/assinaturas/documentos-assinatura.html) e [configuração da tela](src/main/resources/static/js/documentos-assinatura.js).
