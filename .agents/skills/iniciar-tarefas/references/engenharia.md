# Engenharia por tarefa

## Entendimento

Claim curto em linguagem do produto e critérios observáveis no chat. Compare issue, PRD, código e DESIGN.md quando houver tela. O grill-me do repositório pede uma pergunta por vez, com recomendação. Perguntas não substituem investigação. Divergência de produto é decidida antes do código e atualizada no PRD na branch da issue. Registre decisão unilateral, motivo e custo caso esteja errada.

## Código e gates

Worktree por issue; SHA inicial anotado; base atualizada; hooks instalados antes de commitar. Título de commit Conventional Commits em português; corpo explica motivo e efeito; footer com `Modelo:`, `Esforço:` e `Refs:` exatos da execução. Até 200 linhas revisáveis por commit e uma responsabilidade. Escape de limite só com motivo explícito no corpo. Verifique a saída real de compilação, testes focados e suites relevantes do CI. Ausência de workflow não equivale a verde. Teste pulado, cancelado, sem saída ou com falha segue aberto. Use dados fictícios e ambiente descartável para integrações e autorização por empresa.

Revisão conforme `revisao.md`, sempre contra o SHA da tarefa. Verifique autorização, escopo por empresa, segredo, erro, concorrência, alteração de esquema, regressão e qualidade dos testes. Se não houver revisor independente disponível, declare a limitação. Registre rodadas, achados e gates no `lote.py`. Não repita teste instável até passar; diagnostique conforme `testes-instaveis.md`.

## Receita e QA

Por issue, entregue título, URL, branch/PR, links Markdown diretos para a raiz, telas e serviços necessários, acesso de teste, papel/dados fictícios, passos numerados desde o menu e `Esperado:` observável em cada passo, bordas, comandos automatizados, o que o agente rodou e limitações. Confirme que as URLs respondem no ambiente preparado e mantenha-o ativo até o teste manual terminar. A receita deve exercitar o claim na fronteira correta: tela por tela, persistência após releitura, API por fluxo completo, integração por efeito de teste. Nunca invente credencial. A cada reentrega, repita a receita inteira no chat e no PR. `N` volta para correção na mesma branch; `ok` do teste e autorização de merge são condições separadas.

## Telemetria e melhoria

`lote.py new --model --effort` abre lote com procedência. `task` atualiza uma issue; `relay` registra parada para decisão; `cite` marca referência ou script consultado; `close --semana` fecha após checar cobertura; `baseline` lê a série. Modelo/effort diferentes não devem ser comparados como se fossem o mesmo worker. Registre fatos quando ocorrem, não de memória no fim. Candidata a regra nova exige recorrência e revisão conforme `feedback.md`.

## Texto público

Use `voz-guard.sh` em título/corpo de PR e comentário, e revisão humana de tom. Português direto, sem travessão nem caminho absoluto privado. Não alegue teste que não ocorreu. O hook verifica formato de modelo e esforço no commit, mas não prova veracidade: confirme pelos metadados da execução antes de escrever.
