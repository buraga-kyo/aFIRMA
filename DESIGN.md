# Design da aFIRMA

O Trator GLOBAL, em `/afirma/trator`, usa a estrutura visual do Trator de assinaturas, referência para as tabelas da aFIRMA. As demais telas usam a mesma linguagem visual e organizam o conteúdo de acordo com a tarefa.

O [Guia de estilo HTML](src/main/resources/static/guia-de-estilo.html), em `/guia-de-estilo.html`, reúne exemplos interativos.

## Fundamentos visuais

As variáveis abaixo vêm de [assinatura.css](src/main/resources/static/css/assinatura.css). Reaproveite as variáveis e classes do sistema ao compor uma tela.

| Variável | Valor atual | Uso |
| --- | --- | --- |
| `--background` | `#0E2117` | Fundo da tela e de controles |
| `--card` | `#173225` | Painéis e superfície da aba ativa |
| `--secondary` | `#3B2A1A` | Superfícies e detalhes em terra |
| `--border` | `#2E5A3F` | Bordas e divisórias |
| `--foreground` | `#F2F7EC` | Texto principal |
| `--muted-foreground` | `#A9C2AC` | Texto de apoio |
| `--primary` | `#C9FF3D` | Ação principal, foco e aba ativa |
| `--accent` | `#E8792B` | Sombra de destaque e recados de erro |

**Cabeçalho.** A marca abre a página inicial em `/`. Por padrão, exiba apenas a marca **aFIRMA.** no canto superior direito, com texto claro e ponto limão, como na página inicial. Use o próprio fundo da tela. Use `topo topo-marca` e mantenha títulos, descrições, navegação e botões na área de conteúdo. Acrescente itens ao cabeçalho somente a pedido explícito do usuário.

**Tipografia.** Use Inter para textos e controles. A marca **aFIRMA.** usa Archivo Black, peso 400 e espaçamento de `-.075em`. Na barra do Trator, as abas e os comandos usam texto compacto e de peso alto. Apoio e metadados usam o tom secundário.

**Superfícies e controles.** Campos e painéis usam contornos verdes. Botões principais seguem o botão **ENTRAR** da porteira. Use fundo e borda limão, texto verde escuro, cantos retos e sombra laranja de 5 px na horizontal e na vertical. Ao passar o mouse, desloque o botão 2 px para cima e para a esquerda e amplie a sombra para 7 px. Os valores compartilhados ficam em `/css/acoes-firma.css`. No guia HTML, **Mostrar recado** é a demonstração desse botão principal.

O CSS já define as sombras sólidas e deslocadas `--hard-shadow` e `--electric-shadow`. A segunda usa laranja, como nos recados. Preserve o foco visível ao navegar por teclado.

**Espaçamento de botões.** Separe botões dos campos, textos e outros controles. Use `gap` em grupos de ações e deixe pelo menos 16 px entre campos e uma ação que fica abaixo deles. Confira o espaçamento em telas estreitas e largas.

**Wizards.** Reaproveite a barra do wizard de assinatura com etapas numeradas, `aria-current="step"` e ações Voltar e Avançar nas extremidades. Revele cada etapa abaixo da anterior e role até a etapa ativa. Preserve os painéis já abertos ao avançar ou voltar.

**Senhas.** Todo campo de senha começa oculto e inclui o botão de olho, inclusive quando a senha vem de um serviço externo. Use `.entrada-senha`, `.botao-olho` e `/js/visibilidade-senha.js`. Associe o botão ao campo com `aria-controls`, forneça um rótulo acessível e reflita o estado em `aria-pressed`. Confira se o botão alterna a visibilidade pelo teclado no [guia de estilo HTML](src/main/resources/static/guia-de-estilo.html).

**Seletores.** Reaproveite o `select.seletor-posicionamento` do passo Campos do [wizard de assinatura](src/main/resources/templates/paginas/assinaturas/preparar-assinaturas.html) com os estilos de [envelopes.css](src/main/resources/static/css/envelopes.css). Associe o rótulo ao campo. Alinhe o texto ao início do campo e ao centro na vertical, com altura e tipografia iguais às dos campos vizinhos. Preserve o seletor nativo nos navegadores sem `base-select`.

## Estrutura das tabelas

Monte cada tabela com [`FirmaTrator.montar`](src/main/resources/static/js/trator-firma.js), que usa [`FirmaTabela`](src/main/resources/static/js/tabela-core.js). O módulo declara suas colunas, ações, fonte de dados e recursos específicos. Veja o [manual do Trator](TRATOR.md).

| Área | Padrão do Trator |
| --- | --- |
| Barra de comandos | Navegação e ações ficam na mesma faixa, com abas curvas e sobrepostas. A sequência é **aFIRMA.**, **AssineAI**, **Zapiou** e **ADVai**. A marca abre a página inicial. O perfil da empresa tem um link próprio. O Trator de assinaturas reúne ali **+ Assinatura**, **Exportar**, **Importar** e **Colunas**. |
| Cabeçalhos e linhas | Filtros e ordenação pertencem ao cabeçalho. Seleção, ações por linha, largura e ordem das colunas seguem os controles compartilhados. |
| Barra inferior | Reúne a paginação, a quantidade de registros e o controle de largura à direita. A referência usa a linguagem **ÁREA**, **TERRENO** e **Sementes**. |

Os comandos se reorganizam conforme a largura disponível. A tabela pode rolar na horizontal para acomodar colunas. Em telas estreitas, mantenha campos e ações acessíveis e respeite a preferência por movimento reduzido.

## Estados e recados

- **Acesso.** O Trator carrega os registros com a sessão por passkey. A ação **Sair** encerra a sessão.
- **Espera.** O Trator identifica o carregamento com mensagens como “Carregando registros...” na área da tabela e “Carregando documentos e histórico...” no painel de detalhes.
- **Recados.** Use [`mensagens-firma.js`](src/main/resources/static/js/mensagens-firma.js) e [`mensagens-firma.css`](src/main/resources/static/css/mensagens-firma.css). O recado aparece acima e à direita do centro, com sombra laranja e botão de fechar acessível. Informe o que aconteceu em texto. Mantenha documentos, resultados estruturados e resumos em suas áreas.
- **Integração.** Use `data-firma-mensagem` para exibir o texto de um estado existente ou `FirmaMensagens.mostrar(texto, {id, tipo, duracao})` para um recado direto. `duracao: 0` mantém o recado até fechar. Uma atualização da tabela preserva o fechamento feito pelo usuário.

## Onde conferir no código

- [Template do Trator de assinaturas](src/main/resources/templates/paginas/assinaturas/documentos-assinatura.html) e [montagem da tela](src/main/resources/static/js/documentos-assinatura.js).
- [Estilos da barra e das abas](src/main/resources/static/css/trator-firma.css), [estilos compartilhados da tabela](src/main/resources/static/css/tabela-core.css) e [estilos da tela de documentos](src/main/resources/static/css/documentos-assinatura.css).
