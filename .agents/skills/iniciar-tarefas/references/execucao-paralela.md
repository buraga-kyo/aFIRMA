# Lotes, worktrees e workers

Uma issue, uma branch, um worktree. O agente principal controla GitHub, PR, Project, ambiente de teste e conversa com o usuário. Workers editam somente seu worktree, fazem commits e gates locais; não fazem push, PR, merge, mutações no Project, publicação nem perguntas ao usuário. Use workers em lote de três ou mais tarefas ou no piloto automático quando a execução com subagentes estiver autorizada. Para uma ou duas tarefas, implemente no agente principal. Não permita que dois workers alterem o mesmo worktree ou o mesmo banco compartilhado.

Antes de delegar: triagem, claim, critérios, respostas do grill-me, branch criada de `origin/main`, SHA inicial, hook instalado, comandos locais e gates do CI identificados. O prompt do worker deve incluir esses dados, restrições do AGENTS.md e o limite de atuação. Ele devolve JSON com issue, status, branch, worktree, commits, gates e saídas reais, claim, receita, decisões próprias com custo caso estejam erradas, limitações e dúvidas. Arquivo de teste e credenciais reais não passam na mensagem do worker.

Ao receber: confira HEAD, status e diff do worktree; retorno sem alteração correspondente é suspeito. Se o worker falhar, tente uma retomada uma vez; depois implemente no agente principal ou reporte bloqueio. Registre respawns no lote. Revise o diff independentemente conforme `revisao.md` e consolide uma receita por issue. Decisões de produto não são delegadas.

Slots de Compose são 1 a 9; o ambiente só é iniciado para o teste manual. Cada slot tem projeto e portas próprios. Registre qual worktree ocupa cada slot. Antes de subir, confira processos e portas para não derrubar ambiente em uso. Não rode stacks pesados em paralelo além da capacidade observada da máquina.
