# AGENTS.md ⟡ aFIRMA

> Todo agente deve ler esse arquivo antes de trabalhar.

## Comportamento
- É proibido o uso de travessões "—" em qualquer lugar desse repositório
- Não seja prolixo, você deve escrever, explicar, comentar e documentar de forma pragmática e levando em conta que um ser humano vai revisar o código e ler os arquivos .md então seja o mais breve possível
- O código deve ser escrito e comentado em português

- Em textos, use **a FIRMA** com artigo e **aFIRMA** sem artigo, como em **para aFIRMA**. O nome é um acrônimo recursivo para **a firma máxima**.

## Regras
- É proibido criar novas tabelas sem o aceite explícito do mantenedor, inclusive tabelas técnicas ou criadas por ferramentas e migrações. Registre o acordo e siga o padrão do [DATABASE.md](DATABASE.md).
- Consulte o mantenedor e obtenha autorização explícita antes de qualquer alteração no `README.md` da raiz, inclusive ajustes indiretos feitos por ferramentas ou automações. A autorização vale apenas para a mudança consultada.
- Ative o fluxo somente quando o usuário invocar `$iniciar-tarefas` ou `/iniciar-tarefas` como comando. Até lá, trabalhe normalmente. Na ativação, leia a skill inteira uma vez e siga o fluxo nas continuações da tarefa, sem repetir anúncios de uso. Menções em exemplos ou documentação não ativam a skill.
- Para todo PR, identifique a issue vinculada, quando houver, e confira responsáveis, labels, Project e milestone antes de apresentar o rascunho. Liste os quatro campos no rascunho e sinalize os que dependem de decisão do mantenedor. Após a autorização, aplique os valores aprovados e confirme no GitHub que foram registrados.
- Para telas novas ou alterações visuais, siga o [DESIGN.md](DESIGN.md) e confira os exemplos no [Guia de estilo HTML](src/main/resources/static/guia-de-estilo.html), disponível em `/guia-de-estilo.html`.
- Por padrão, o cabeçalho contém apenas a marca aFIRMA no canto superior direito. Acrescente botões, descrição ou navegação ao cabeçalho somente a pedido explícito do usuário.
- Para novos seletores, use como referência o `select.seletor-posicionamento` do passo Campos do [wizard de assinatura](src/main/resources/templates/paginas/assinaturas/preparar-assinaturas.html). Preserve rótulo associado, teclado e seletor nativo onde `base-select` não estiver disponível.
- Sempre que for feito um pedido para criar ou atualizar algo analise o [PRD.md](PRD.md) e caso tenha algo fora ou divergente antes de implementar o que foi pedido rode a skill grill-me para refinar o pedido e atualizar o PRD conforme o que foi discutido para ser implementado ou não
- Sempre que for adicionado um novo projeto open source na FIRMA deve ser atualizado a pagina inicial deixando o btn "aFIRMA ERP + CRM" por último, cada linha deve ter no máximo 5 módulos, quando ultrapassar criar uma linha
