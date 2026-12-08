#!/usr/bin/env bash
set -euo pipefail
skill="$(cd "$(dirname "$0")/.." && pwd)"
tmp="$(mktemp -d)"; trap 'rm -rf "$tmp"' EXIT
repo="$tmp/repo"; wt="$tmp/wt"
git init -q "$repo"
git -C "$repo" config user.name Teste
git -C "$repo" config user.email teste@example.invalid
touch "$repo/base"; git -C "$repo" add base; git -C "$repo" commit -qm base
base="$(git -C "$repo" rev-parse HEAD)"
git -C "$repo" worktree add -qb 123-assunto "$wt"
bash "$skill/scripts/install-worktree-hooks.sh" "$wt" >/dev/null
printf 'feat: teste\n\nExplica o motivo e o efeito.\n\nModelo: gpt-6.2-sol\nEsforço: high\nRefs: #123\n\nCo-authored-by: Codex <codex@openai.com>\n' > "$tmp/ok"
(cd "$wt" && bash "$skill/scripts/hooks/commit-msg" "$tmp/ok")
printf 'feat: teste\n\nModelo: gpt-6.2-sol\nEsforço: high\nRefs: #999\n\nCo-authored-by: Codex <codex@openai.com>\n' > "$tmp/bad"
if (cd "$wt" && bash "$skill/scripts/hooks/commit-msg" "$tmp/bad") 2>/dev/null; then echo 'Hook aceitou issue errada' >&2; exit 1; fi
printf 'feat: teste\n\nRefs: #123\n' > "$tmp/sem-modelo"
if (cd "$wt" && bash "$skill/scripts/hooks/commit-msg" "$tmp/sem-modelo") 2>/dev/null; then echo 'Hook aceitou commit sem modelo' >&2; exit 1; fi
sed '/^Co-authored-by:/d' "$tmp/ok" > "$tmp/sem-coautor"
if (cd "$wt" && bash "$skill/scripts/hooks/commit-msg" "$tmp/sem-coautor") 2>/dev/null; then echo 'Hook aceitou commit sem coautor' >&2; exit 1; fi
python3 - "$wt" <<'PY'
from pathlib import Path
import sys
Path(sys.argv[1], 'big.txt').write_text('x\n'*201)
PY
git -C "$wt" add big.txt
if (cd "$wt" && bash "$skill/scripts/hooks/pre-commit") 2>/dev/null; then echo 'Hook aceitou commit grande' >&2; exit 1; fi
git -C "$wt" reset -q; rm "$wt/big.txt"; printf 'x\n' > "$wt/small.txt"; git -C "$wt" add small.txt
git -C "$wt" commit -q -F "$tmp/ok"
git -C "$wt" log -1 --format=%B | git interpret-trailers --parse | grep -Fx 'Co-authored-by: Codex <codex@openai.com>' >/dev/null
[[ "$(git -C "$wt" log -1 --format=%an)" == Teste ]]
bash "$skill/scripts/pr-size-guard.sh" "$wt" "$base" | grep -q 'linhas revisáveis: 1'
bash "$skill/scripts/review-package.sh" "$wt" "$base" "$tmp/review.md" >/dev/null
grep -q 'small.txt' "$tmp/review.md"
mkdir -p "$tmp/bin"
cat > "$tmp/bin/gh" <<'GH'
#!/usr/bin/env bash
if [[ "$1 $2" == 'issue view' ]]; then printf '%s\n' '{"number":123,"url":"https://github.com/buraga-kyo/aFIRMA/issues/123","assignees":[{"login":"buraga-kyo"}],"labels":[{"name":"enhancement"}],"milestone":{"title":"Entrega de teste"}}'; exit; fi
if [[ "$1 $2" == 'project item-list' ]]; then printf '%s\n' '{"items":[{"id":"item","status":"EM ANDAMENTO","content":{"url":"https://github.com/buraga-kyo/aFIRMA/issues/123"}}]}'; exit; fi
if [[ "$1 $2" == 'pr list' ]]; then printf '%s\n' '[]'; exit; fi
if [[ "$1 $2" == 'pr view' && "$*" == *mergeable* ]]; then
  printf '%s\n' '{"state":"OPEN","baseRefName":"main","headRefOid":"sha","isDraft":false,"mergeable":"MERGEABLE","title":"feat: teste"}'; exit
fi
if [[ "$1 $2" == 'pr checks' ]]; then
  printf '%s\n' '[{"name":"Verificações do aFIRMA","state":"SUCCESS"},{"name":"Publicar imagem","state":"SKIPPED"}]'; exit
fi
if [[ "$1 $2" == 'api --paginate' ]]; then
  base64 -w0 "$AFIRMA_MENSAGEM_TESTE"; printf '\n'
  base64 -w0 "$AFIRMA_MENSAGEM_TESTE"; printf '\n'
  exit
fi
if [[ "$1 $2" == 'pr merge' ]]; then
  while [[ "$1" != --body-file ]]; do shift; done
  cp "$2" "$AFIRMA_CORPO_SQUASH"
  exit
fi
if [[ "$1 $2" == 'pr view' && "$*" == *mergeCommit* ]]; then
  printf '%s\n' '{"state":"MERGED","baseRefName":"main","mergedAt":"2026-01-01T00:00:00Z","mergeCommit":{"oid":"sha"}}'; exit
fi
if [[ "$1 $2" == 'api repos/buraga-kyo/aFIRMA/commits/sha' ]]; then echo sha; exit; fi
if [[ "$1 $2" == 'api repos/buraga-kyo/aFIRMA/compare/sha...main' ]]; then echo identical; exit; fi
echo 'chamada gh inesperada' >&2; exit 1
GH
chmod +x "$tmp/bin/gh"
cat > "$tmp/pr.md" <<'MD'
Refs #123

## O que
Teste de prévia.

## Como testar
1. Abra [a aplicação](http://127.0.0.1:8188/), clique em Testar.
   Esperado: resultado visível.
MD
PATH="$tmp/bin:$PATH" python3 "$skill/scripts/pr-create.py" "$wt" 123 --title 'feat(teste): mostrar prévia' --body-file "$tmp/pr.md" | grep -q 'DRY RUN'
sed '/Esperado:/d' "$tmp/pr.md" > "$tmp/pr-vago.md"
if python3 "$skill/scripts/receita-guard.py" "$tmp/pr-vago.md" 2>/dev/null; then echo 'Receita vaga passou' >&2; exit 1; fi
cat > "$tmp/entrega.md" <<'MD'
## Receita de teste #123

**Ambiente** [Aplicação](http://127.0.0.1:8188/)
**Dados e acesso** Conta fictícia sem cadastro anterior.

1. Abra o cadastro pela página inicial.
   **Esperado:** os campos do cadastro aparecem.

## Verificação

O teste local passou.
MD
python3 "$skill/scripts/receita-guard.py" --entrega "$tmp/entrega.md"
if python3 "$skill/scripts/receita-guard.py" --entrega "$tmp/pr.md" 2>/dev/null; then
  echo 'Entrega sem receita própria passou' >&2; exit 1
fi
sed '/^\*\*Dados e acesso\*\*/d' "$tmp/entrega.md" > "$tmp/entrega-incompleta.md"
if python3 "$skill/scripts/receita-guard.py" --entrega "$tmp/entrega-incompleta.md" 2>/dev/null; then
  echo 'Entrega sem dados de teste passou' >&2; exit 1
fi
if bash "$skill/scripts/ship-main.sh" 123 2>/dev/null; then echo 'Merge sem autorização passou' >&2; exit 1; fi
AFIRMA_MENSAGEM_TESTE="$tmp/ok" AFIRMA_CORPO_SQUASH="$tmp/squash" PATH="$tmp/bin:$PATH" \
  bash "$skill/scripts/ship-main.sh" 123 --aprovado-pelo-usuario >/dev/null
grep -Fx 'Explica o motivo e o efeito.' "$tmp/squash" >/dev/null
grep -Fx 'Modelo: gpt-6.2-sol' "$tmp/squash" >/dev/null
[[ "$(git interpret-trailers --parse "$tmp/squash")" == 'Co-authored-by: Codex <codex@openai.com>' ]]
printf 'texto correto\n' | bash "$skill/scripts/voz-guard.sh" - >/dev/null
if printf 'texto \u2014 ruim\n' | bash "$skill/scripts/voz-guard.sh" - 2>/dev/null; then echo 'Voz aceitou travessão' >&2; exit 1; fi
AFIRMA_LEDGER_DIR="$tmp/lotes" python3 "$skill/scripts/lote.py" new --model gpt-6.2-sol --effort high > "$tmp/path"
AFIRMA_LEDGER_DIR="$tmp/lotes" python3 "$skill/scripts/lote.py" task "$(cat "$tmp/path")" 123 --status review --qa-rounds 1 >/dev/null
printf "(#123) entrega de teste\n" > "$tmp/semana.md"
AFIRMA_LEDGER_DIR="$tmp/lotes" python3 "$skill/scripts/lote.py" close "$(cat "$tmp/path")" --semana "$tmp/semana.md" | grep -q '"closed":'
echo 'testes locais: ok'
