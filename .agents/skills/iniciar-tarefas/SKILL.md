---
name: iniciar-tarefas
description: Uso exclusivo por comando explícito ($iniciar-tarefas ou /iniciar-tarefas). Cria, retoma, implementa, revisa e entrega tarefas apenas do repositório buraga-kyo/aFIRMA no GitHub Project #6, com worktree, teste manual do usuário, PR para main, piloto automático e planejamento semanal.
metadata:
  version: 7.2.0-afirma
  author: Matheus Braga Almeida
---

# Iniciar tarefas do aFIRMA

Ative o fluxo somente quando o usuário invocar `$iniciar-tarefas` ou `/iniciar-tarefas` como comando. Até lá, trabalhe normalmente. Na ativação, leia a skill inteira uma vez e siga o fluxo nas continuações da tarefa, sem repetir anúncios de uso. Menções em exemplos ou documentação não ativam a skill.

Escopo único: `buraga-kyo/aFIRMA` e Project `buraga-kyo/6`. Leia `AGENTS.md`, `PRD.md` e, para telas, `DESIGN.md` do commit atual antes de editar. Código e comentários em português, breves e sem travessão. Issue, Project e repositório são fontes de verdade; ledger local é registro da execução. O usuário escolhe tarefas, salvo pedido explícito de piloto automático.

## Contrato acordado

- Uma issue por responsabilidade, um worktree e um PR por issue, base `main`. Antes de criar, pesquise duplicatas, pai e dependências. Issue nova entra no Project #6. Ao assumir uma tarefa, preencha assignee, label e milestone da issue e confirme o status no Project. Não use item rascunho para trabalho de código.
- O usuário valida o produto manualmente. O agente roda gates locais e regressão automatizada pertinentes e prepara o ambiente local para o teste dele. Evidência automática não substitui o aceite manual exigido pelo PRD.
- Entregue a receita e aguarde o teste manual. Se o usuário relatar erro, corrija e reentregue a receita. Após o primeiro ok, apresente no chat o título e a descrição completos do PR. Aguarde um segundo ok sobre esse texto antes de criar o PR no GitHub. Se houver ajustes de texto, reapresente a versão final. Isso vale também no piloto automático e para PR em modo draft. Merge exige `ok` do teste e autorização explícita de merge. Neste Project, `EM PRODUÇÂO` significa merge confirmado em `main`, não prova de deploy externo.
- Não preencha `Pontos`. Registre modelo exato e esforço real do agente que produziu cada commit; se os metadados faltarem, pergunte antes de commitar.

## Escritas e idempotência

Moves de trabalho para `EM ANDAMENTO`, `EM REVISÃO` e `EM TESTES` acompanham fatos comprovados e podem ser feitos autonomamente. `INVALIDADO PELO QA` acompanha reprovação do usuário. `EM PRODUÇÂO` só após prova do merge. Assignee, label de classificação, milestone e Project são preenchidos ao assumir a issue e replicados no PR na abertura; a issue aparece em Development. Comentário e publicação de entrega: faça `--dry-run`/prévia, mostre ao usuário e execute somente após o ok. O pedido de criar e executar autoriza a criação da issue refinada. Não repita escrita por falta de saída: releia issue, item ou PR, e recupere só a etapa faltante. Use `projeto.py ensure-project <n>` para completar vínculo após criação parcial. Veja [github-project.md](references/github-project.md) e [contratos.md](references/contratos.md).

## Roteamento por status

| Status | Próxima ação |
|---|---|
| `A FAZER` | triagem, claim, grill-me, worktree, mover para `EM ANDAMENTO`, implementar |
| `EM ANDAMENTO` | retomar branch/PR/worktree, implementar ou resolver bloqueio |
| `EM REVISÃO` | conferir código e revisão, subir ambiente, reentregar receita completa; não refazer código sem defeito |
| `EM TESTES` | manter ambiente e receita disponíveis; aguardar parecer do usuário |
| `INVALIDADO PELO QA` | ler feedback, retomar a mesma issue e branch, corrigir, repetir gates, revisão e receita |
| `EM PRODUÇÂO` | confirmar merge e encerrar; não reimplementar como tarefa nova |

Se issue fechada estiver invalidada pelo QA, inspecione o histórico e reabra a mesma issue antes da correção. Status ambíguo, assignee diferente, PR duplicado ou branch divergente bloqueia escrita até resolver a evidência.

## Fase 0: preflight e lote

Rode `scripts/preflight.sh <clone>` uma vez por repo/sessão. Ele confirma identidade, Project, campos, base, ferramentas e Compose e informa gates locais e CI encontrados. Falha essencial bloqueia mutação remota; ausência de workflow não vira CI verde. Abra ou retome um lote com `python3 scripts/lote.py new --model <id> --effort <nível>`; guarde o caminho. Registre fatos no momento: task, relay, cite, revisão, QA, CI e workers. [engenharia.md](references/engenharia.md).

## Fase 1: entender

`projeto.py scan` mostra a fila. Para cada número escolhido, `projeto.py get <n>` e `triagem.py <n> <clone>` conferem issue, Project, assignee, PRs e branches. Decida label existente e milestone pertinente; se não existir milestone adequado, resolva a decisão antes de começar. Rode `scripts/metadados.py claim <n> --label <nome> --milestone <nome> --execute` e confira a issue preenchida no Project. Depois, `scripts/pull.py <n> --clone <clone> --lote-dir <diretorio>` captura `fila.md` e `meta.json` conforme [contratos.md](references/contratos.md); não releia ou reescreva informação já capturada sem motivo. Compare pedido, código, PRD e DESIGN.md quando houver interface. Registre no chat o objetivo em uma frase e critérios observáveis.

### Acerto de escopo antes de implementar

Se houver dúvida sobre a intenção do usuário, mais de uma interpretação com efeitos diferentes, ou uma dependência exigir desviar do pedido, pare antes de editar o trecho afetado e aplique [grill-me](../grill-me/SKILL.md). Isso vale mesmo sem divergência no PRD e também durante uma implementação ou correção de QA. Consulte o código para resolver dúvidas factuais. Para decisões de produto, fluxo, interface ou regras, explique o efeito de cada alternativa, recomende uma e faça uma pergunta por vez. Aguarde a resposta e registre o acordo no chat antes de implementar. Silêncio e sugestões do agente não autorizam decisões.

Preserve os comportamentos existentes fora do que foi acordado. Em interfaces, confira o antes e o depois para verificar cabeçalhos, espaçamento e navegação entre etapas. Se o acordo alterar uma regra do PRD, atualize o PRD na mesma branch.

Se houver dúvida sobre quem serve uma rota, rode `scripts/qual-rota.sh <clone> <fragmento>` antes de duplicar backend. Pergunte só o que não puder descobrir no código. Bloqueio externo fica fora da fila de implementação, com motivo e próximo responsável registrados.

## Fase 2: código

Crie ou retome worktree a partir de `origin/main`, registre SHA inicial, sincronize base e instale `scripts/install-worktree-hooks.sh <wt>`. Cada commit: uma responsabilidade, até 200 linhas revisáveis, título curto Conventional Commits em português, corpo com motivo/efeito, `Modelo: <id exato>`, `Esforço: <nível exato>`, `Refs: #<n>` e coautoria do agente. Use a identidade GitHub do humano como autor e preserve a descrição e os trailers no squash. Não use fechamento automático da issue. [worktrees.md](references/worktrees.md).

Rode gate local focado e os gates de CI que existirem; não marque teste pulado, cancelado ou sem saída como verde. Falha instável segue [testes-instaveis.md](references/testes-instaveis.md), sem repetição até passar. Em lote de três ou mais tarefas ou piloto automático, use um worker por issue quando subagentes estiverem autorizados; principal controla todas as mutações externas. [execucao-paralela.md](references/execucao-paralela.md).

## Fase 2.6: revisão

Empacote diff completo contra SHA inicial com `scripts/review-package.sh <wt> <base> <arquivo>`. Revisor independente, quando disponível e autorizado, dá dois vereditos: conformidade critério por critério e qualidade. Critical/Important entram em correção, até três rodadas. Auto-revisão não é independente. Registre achados e custo; se dispensar revisão, justifique. [revisao.md](references/revisao.md).

## Fase 3: receita e QA

Prepare ambiente com `scripts/up-worktree-env.sh <wt> <slot>` quando necessário. Confirme acesso HTTP com `scripts/smoke-acesso.sh <url-raiz>` e cada rota citada; isso não substitui login nem teste do produto. A receita deve trazer links Markdown clicáveis para as telas e serviços efetivamente necessários, condição inicial, dados fictícios, acesso de teste, navegação exata, ações numeradas e um `Esperado:` observável em cada passo; inclua casos de borda, persistência após recarga, comandos automatizados, o que rodou e limitações. Se a URL depende de ambiente local, mantenha o ambiente ativo até o usuário terminar. Nunca invente credenciais nem publique segredo. Mova para `EM REVISÃO`; quando o usuário iniciar o teste, para `EM TESTES`. Reentrega repete a receita inteira. `N`: mova para `INVALIDADO PELO QA`, corrija na mesma branch, repita gates, revisão e receita. `ok` parcial libera só a issue aprovada. A prova tem de atingir a fronteira do claim, não um proxy conveniente.

Antes de encerrar uma implementação ou reentrega, prepare o texto da resposta final e rode `scripts/receita-guard.py --entrega <arquivo>`. Envie a receita completa na própria resposta final, inclusive quando o PR ou o CI estiverem pendentes. Links para um PR e relatos de testes automatizados complementam a receita. Use uma seção `## Receita de teste` por fluxo entregue, identifique as issues e inclua `## Verificação` com resultados reais e limitações. [contratos.md](references/contratos.md).

## Fase 4: PR e merge

Somente após o aceite manual e a aprovação da última prévia do texto, faça push, confirme branch remota e abra ou re-use PR normal para `main` com `scripts/pr-create.py --execute --teste-aprovado --texto-aprovado`; corpo conforme [template-pr.md](references/template-pr.md), com receita e resultados reais. O script exige metadados completos na issue, cria o PR com assignee, labels, milestone e Project, sincroniza status e vínculo Development, e relê tudo. `pr-size-guard.sh` avisa acima de 400 linhas revisáveis. Confira CI, inclusive suites puladas/canceladas; até três tentativas de correção. Sem workflow, peça autorização específica para o merge sem CI. Só depois de `ok` do teste e autorização do merge use `scripts/ship-main.sh <pr> --aprovado-pelo-usuario` (e `--sem-ci-autorizado` se aprovado). `verify-merged.sh` prova commit em `main`.

Prepare comentário de entrega e receita em `entrega.md`. Rode `scripts/publicar.py publish <n> --pr <pr> --body-file <comentário>` para prévia; após ok, acrescente `--execute --aprovado-pelo-usuario`. A publicação verifica merge, evita comentário duplicado, fecha issue e move para `EM PRODUÇÂO`, com leitura após cada etapa. Comentários avulsos e links de arquivos passam por `publicar.py` com prévia e autorização. Para arquivo externo, `attach-link` publica uma referência HTTPS já acessível; não faz upload binário. Não publique texto que atribua ao usuário testes não relatados.

## Piloto automático

Só quando o usuário pedir. Elegíveis: issue atribuída a ele, escopo pequeno e claro, sem decisão de produto pendente, alteração arriscada no banco ou dependência externa irresolvida. Pode criar issue refinada, implementar, rodar gates, revisar, preparar o ambiente e entregar a receita. Aguarde os dois aceites da fase de PR. Não faz merge nem publica comentário/label de entrega sem retorno do usuário. Dúvida de escopo: deixe a issue pendente de acordo pelo grill-me e siga as demais. Ao retorno, entregue uma mensagem com receitas completas e tarefas puladas. Worker falho tem no máximo uma retomada antes de voltar ao principal.

## Fechamento e semana

Desligue ambientes terminados com `down-worktree-env.sh`; preserve alterações locais antes de remover worktree. Escreva uma seção `(#<n>)` por issue no relato narrativo de sexta, com o que foi feito, como, evidências, teste manual relatado e comandos. `semana.py init|show|check` usa `work/afirma-semana` ou `AFIRMA_WEEKLY_DIR`. Feche lote com `lote.py close <arquivo> --semana <relato>`: issue ausente bloqueia fechamento. Segunda sob demanda: carry-over da sexta, Project atual, PRs, prioridades e decisões para o usuário. [governanca.md](references/governanca.md). Sinalize falhas da skill para revisão posterior; promova regra permanente só com recorrência corroborada. [feedback.md](references/feedback.md).
