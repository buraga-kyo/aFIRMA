# Planejamento e relato semanal

A sexta é histórico narrativo, escrito no momento da entrega e atualizado durante a semana. Use `python3 scripts/semana.py init sexta` para criar o arquivo de `work/afirma-semana` (ou `AFIRMA_WEEKLY_DIR`). Cada frente tem título e resumo de uma ou duas frases. Cada issue do lote tem seção `(#<n>) <claim>` com: o que fiz, como fiz, o que o agente verificou, o que o usuário testou, comandos copiáveis, PR e pendências. Não atribua ao usuário teste que ele não relatou. Questões bloqueadas ficam numa seção própria com responsável e próxima ação. Termine com a próxima semana.

`semana.py check --lote <arquivo> --file <relato>` recusa relato que omite uma issue. `lote.py close --semana` executa a mesma checagem. A seção pode indicar bloqueada ou invalidada, mas não pode sumir. A checagem confirma cobertura de IDs, não qualidade da narrativa: releia o texto antes de apresentar.

Segunda, sob demanda: leia a sexta anterior com `semana.py show sexta`, consulte Project e PRs atuais com `semana.sh`, crie `semana.py init segunda`, proponha prioridades, carry-over, bloqueios e decisões. O usuário decide a prioridade final. A leitura de estado atual vence texto semanal antigo. Não programe reunião automaticamente.

No encerramento do lote, mostre por issue: claim, estado, PR, teste manual, gates, revisões, bloqueios e próximo passo. Use `lote.py baseline` sob demanda para comparar QA, CI e paradas para decisão; compare lotes com mesmo modelo e esforço.
