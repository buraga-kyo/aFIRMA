# Revisão de tarefa

A revisão ocorre depois dos gates locais e antes da receita manual. A autoridade é o claim, os critérios observáveis, as decisões do grill-me, o PRD e o diff completo contra o SHA de partida. O relatório de quem implementou é alegação, não prova.

Para cada critério, dê um veredito: cumpre, falta, sobra, entendeu errado ou não verificável pelo diff. Depois examine autorização por empresa, segredos, tratamento de erro, concorrência, regressão, testes que afirmam comportamento e manutenção. Cite arquivo e linha. Classifique Critical, Important ou Minor; Critical e Important devem ser corrigidos. Faça no máximo três rodadas, registrando custo e achados no lote. Se o diff é trivial, registre por que dispensou revisão independente.

Quando houver autorização para subagentes, passe ao revisor somente claim, critérios, decisões, SHA e caminho do pacote de revisão. Revisor é somente leitura, não altera branch, não empurra código e não conversa com o usuário. Ele não deve apenas concordar com o autor. Use um revisor independente mesmo quando um worker implementou a tarefa. O agente principal consolida achados e pede correções ao worker ou as faz diretamente. Quando subagentes não estiverem disponíveis, documente que a revisão foi feita pelo próprio agente; não a apresente como independente.

Formato obrigatório: conformidade por critério; achados com gravidade, localização, impacto e correção; evidência não verificável; veredito de qualidade; rodadas de correção. Falha de teste relatada pelo autor não é descartada por uma repetição que passou.
