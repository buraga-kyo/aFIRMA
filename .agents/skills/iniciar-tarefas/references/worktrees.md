# Worktrees e ambiente local

Localize o clone de `buraga-kyo/aFIRMA`, confirme remoto e status, busque `origin/main`. Reuse branch/PR existente após a triagem; não crie nova branch para correção de QA sem motivo. Para issue nova: `git worktree add -b <numero>-<assunto> <diretorio> origin/main`. Registre SHA inicial, instale hooks com `install-worktree-hooks.sh` no worktree e confira `core.hooksPath`. Antes do PR, integre `origin/main`, preserve a intenção da issue e repita gates que o conflito afeta. Não altere checkout principal nem outro worktree.

## Autoria dos commits

Use o nome e o e-mail associados à conta GitHub do humano como autor. Confira com `git var GIT_AUTHOR_IDENT` e use `git commit --author="Nome <e-mail>"` quando a configuração do clone apontar para outra identidade. Para Codex, use o trailer do [commit de referência](https://github.com/buraga-kyo/aFIRMA/commit/24d7fbd6cb53544f07a45d6d42c04a2849bd9e8b). Para outro agente, use a identidade oficial dele.

Deixe uma linha em branco antes do bloco final de coautoria para que o Git reconheça o trailer. Exemplo de mensagem:

```text
fix(ci): preparar o cache do Maven

Resolve as dependências antes da varredura para evitar consultas
repetidas ao Maven Central durante a análise.

Modelo: gpt-6.2-sol
Esforço: low
Refs: #123

Co-authored-by: Codex <codex@openai.com>
```

O squash deve preservar as descrições e os metadados dos commits, com os coautores reunidos no bloco final de trailers. Confira a autoria no commit publicado.

## Ambiente local

O repositório atual tem Java/Maven wrapper e `compose.dev.yaml`. Use o preflight para confirmar ferramentas e comandos atuais. `up-worktree-env.sh <wt> <slot>` usa projeto Compose e portas próprias para cada slot, recusa slot ocupado e exige resposta HTTP sem erro. `down-worktree-env.sh` desliga o projeto sem apagar volumes. Confira saúde dos serviços, login e fluxo de teste da issue antes de prometer uma URL; resposta da raiz não prova o caminho completo. Segredos reais não entram na receita. Quando houver canal externo ainda sem configuração, informe a limitação.

O usuário valida manualmente o produto. O agente pode rodar regressão automatizada apropriada e preparar ambiente, mas não declara aceite manual. Para assinatura, respeite o PRD atual: cada opção liberada requer execução real em ambiente de teste, regressão automatizada e validação pessoal do responsável. Desligue ambiente só quando ele terminar; remova worktree apenas depois de conferir alterações e commits locais.
