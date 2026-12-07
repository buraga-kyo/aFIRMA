# Atomic Design da FIRMA

Este documento define como organizar e compor o frontend da aFIRMA com Thymeleaf, CSS e JavaScript. Aplica-se a todo o frontend. A reorganização será feita por módulos, preservando os fluxos existentes em cada etapa.

Use [DESIGN.md](DESIGN.md) para as decisões visuais, [TRATOR.md](TRATOR.md) para o contrato das tabelas e [PRD.md](PRD.md) para o comportamento do produto.

## Camadas

| Camada | Responsabilidade | Exemplo na aFIRMA |
| --- | --- | --- |
| Átomo | Controle ou elemento visual que cumpre uma função básica. | Botão `.acao`, rótulo, campo, ícone ou indicador de estado. |
| Molécula | Conjunto pequeno de elementos que cumpre uma tarefa. | Campo de busca com botão ou controle de paginação com seletor de quantidade. |
| Organismo | Seção da interface com controles e estados coordenados. | Barra de comandos do Trator, rodapé de acesso, diálogo de histórico ou tabela compartilhada. |
| Template | Estrutura de página com regiões que recebem conteúdo e configurações. | Estrutura do Trator com espaços para comandos, abas, tabela e rodapé. |
| Página | Tela concreta que liga rota, dados, eventos e regras da tarefa à estrutura compartilhada. | Trator de Assinatura, Regras de Negócio ou wizard de **+ Assinatura**. |

As camadas classificam responsabilidades. Um átomo pode ser um elemento HTML com uma classe compartilhada. Crie um fragmento quando houver marcação ou comportamento que valha a pena centralizar. Cores, fontes e espaçamentos são fundamentos visuais definidos no CSS e documentados em `DESIGN.md`.

## Como classificar

1. A peça é a tela aberta por uma rota e integra dados e ações específicos? É uma **página**.
2. Define a estrutura da tela e recebe o conteúdo das regiões? É um **template**.
3. Forma uma seção reconhecível e coordena vários controles ou estados? É um **organismo**.
4. Reúne controles para realizar uma única tarefa? É uma **molécula**.
5. Representa um elemento básico usado em outras composições? É um **átomo**.

Em caso de dúvida, classifique pela tarefa da peça. Um campo de busca continua sendo molécula quando tem validação. A seção que combina busca, abas e comandos é organismo. Um arquivo em `templates/` ou um elemento HTML `<template>` pode exercer qualquer papel, conforme o que contém.

## Organização de destino

| Conteúdo | Local |
| --- | --- |
| Átomos compartilhados em Thymeleaf | `src/main/resources/templates/fragmentos/atomos/` |
| Moléculas compartilhadas em Thymeleaf | `src/main/resources/templates/fragmentos/moleculas/` |
| Organismos compartilhados em Thymeleaf | `src/main/resources/templates/fragmentos/organismos/` |
| Estruturas compartilhadas de página em Thymeleaf | `src/main/resources/templates/fragmentos/modelos/` |
| Páginas Thymeleaf | `src/main/resources/templates/paginas/<modulo>/`, identificadas pela tela |
| JavaScript e CSS da tela | `src/main/resources/static/js/` e `src/main/resources/static/css/`, identificados pela tela ou módulo |

Use nomes em português e arquivos em minúsculas com hífens. Ao mover uma página ou fragmento, atualize os controladores, consumidores e testes no mesmo passo. As URLs públicas continuam apontando para as mesmas telas.

O editor de e-mail em `frontend/email/` também segue as responsabilidades das camadas. Seus componentes React permanecem no projeto do editor e são organizados por camada conforme forem compartilhados. A página Thymeleaf que hospeda o editor integra o componente ao fluxo da tela.

## Composição e responsabilidades

- A página compõe templates, organismos, moléculas e átomos. Um template compõe seções e elementos menores. Organismos podem combinar outros organismos independentes, moléculas e átomos. Moléculas usam átomos. Evite ciclos e dependências de peças compartilhadas em páginas concretas.
- Declare parâmetros nos fragmentos Thymeleaf e passe dados ou use slots na composição. No JavaScript, receba o elemento de destino, a configuração e os callbacks necessários. Identificadores e seletores de uma tela pertencem à montagem daquela tela.
- Átomos podem representar estados básicos, como foco e desabilitado. Moléculas cuidam da interação da sua tarefa. Organismos podem coordenar seleção, paginação, diálogos e ordenação por interfaces compartilhadas.
- O controlador Java e o script da página ligam autenticação, endpoints e operações do domínio. Um componente compartilhado pode invocar um carregador fornecido pela página. O carregamento remoto de `FirmaTabela` segue o contrato de [TRATOR.md](TRATOR.md).
- Reuse as variáveis e classes de [DESIGN.md](DESIGN.md). Aplique variantes com classes e atributos de estado. Mantenha o estilo restrito ao componente e preserve foco, rótulos e mensagens de estado.
- Trate integrações como o editor BPMN e o editor de e-mail como organismos na interface. A página fornece o documento, as permissões e as ações de salvar ou publicar.

### Exemplo no Trator

**Regras de Negócio** é uma página. Ela usa `FirmaTrator.montar` para fornecer colunas, endpoint e comandos. A montagem compõe a estrutura compartilhada, e `FirmaTabela` fornece o organismo de tabela. **Abrir BPMN** é um botão que dispara uma ação da página. O editor é um organismo que recebe o diagrama e permite sua edição.

Consulte a [página](src/main/resources/templates/paginas/regras-de-negocio/regras-negocio.html), seu [script](src/main/resources/static/js/regras-negocio.js) e a [montagem compartilhada](src/main/resources/static/js/trator-firma.js).

## Checklist de migração

- Identifique as rotas, os componentes compartilhados e os consumidores do módulo.
- Classifique as peças. Reutilize componentes existentes e extraia marcação quando houver um padrão compartilhado.
- Atualize os caminhos dos fragmentos, scripts e estilos junto dos consumidores.
- Confira as telas afetadas com dados reais de teste, vazios e longos. Teste carregamento, falhas, navegação por teclado e tela estreita quando aplicável.
- Rode os testes existentes do módulo e confira os fluxos de acesso e as ações que a tela já oferece. Para tabelas, valide a montagem compartilhada, os filtros, a ordenação, a paginação e os comandos usados pela tela.

Referência metodológica: [Atomic Design, Brad Frost](https://atomicdesign.bradfrost.com/chapter-2/).
