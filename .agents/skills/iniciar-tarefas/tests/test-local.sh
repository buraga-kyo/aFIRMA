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
printf 'feat: teste\n\nModelo: gpt-6.2-sol\nEsforço: high\nRefs: #123\n' > "$tmp/ok"
(cd "$wt" && bash "$skill/scripts/hooks/commit-msg" "$tmp/ok")
printf 'feat: teste\n\nModelo: gpt-6.2-sol\nEsforço: high\nRefs: #999\n' > "$tmp/bad"
if (cd "$wt" && bash "$skill/scripts/hooks/commit-msg" "$tmp/bad") 2>/dev/null; then echo 'Hook aceitou issue errada' >&2; exit 1; fi
printf 'feat: teste\n\nRefs: #123\n' > "$tmp/sem-modelo"
if (cd "$wt" && bash "$skill/scripts/hooks/commit-msg" "$tmp/sem-modelo") 2>/dev/null; then echo 'Hook aceitou commit sem modelo' >&2; exit 1; fi
python3 - "$wt" <<'PY'
from pathlib import Path
import sys
Path(sys.argv[1], 'big.txt').write_text('x\n'*201)
PY
git -C "$wt" add big.txt
if (cd "$wt" && bash "$skill/scripts/hooks/pre-commit") 2>/dev/null; then echo 'Hook aceitou commit grande' >&2; exit 1; fi
git -C "$wt" reset -q; rm "$wt/big.txt"; printf 'x\n' > "$wt/small.txt"; git -C "$wt" add small.txt
(cd "$wt" && git commit -qm $'feat: teste\n\nModelo: gpt-6.2-sol\nEsforço: high\nRefs: #123')
bash "$skill/scripts/pr-size-guard.sh" "$wt" "$base" | grep -q 'linhas revisáveis: 1'
bash "$skill/scripts/review-package.sh" "$wt" "$base" "$tmp/review.md" >/dev/null
grep -q 'small.txt' "$tmp/review.md"
mkdir -p "$tmp/bin"
cat > "$tmp/bin/gh" <<'GH'
#!/usr/bin/env bash
if [[ "$1 $2" == 'issue view' ]]; then printf '%s\n' '{"number":123,"url":"https://github.com/buraga-kyo/aFIRMA/issues/123","assignees":[{"login":"buraga-kyo"}],"labels":[{"name":"enhancement"}],"milestone":{"title":"Entrega de teste"}}'; exit; fi
if [[ "$1 $2" == 'project item-list' ]]; then printf '%s\n' '{"items":[{"id":"item","status":"EM ANDAMENTO","content":{"url":"https://github.com/buraga-kyo/aFIRMA/issues/123"}}]}'; exit; fi
if [[ "$1 $2" == 'pr list' ]]; then printf '%s\n' '[]'; exit; fi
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
if bash "$skill/scripts/ship-main.sh" 123 2>/dev/null; then echo 'Merge sem autorização passou' >&2; exit 1; fi
printf 'texto correto\n' | bash "$skill/scripts/voz-guard.sh" - >/dev/null
if printf 'texto \u2014 ruim\n' | bash "$skill/scripts/voz-guard.sh" - 2>/dev/null; then echo 'Voz aceitou travessão' >&2; exit 1; fi
AFIRMA_LEDGER_DIR="$tmp/lotes" python3 "$skill/scripts/lote.py" new --model gpt-6.2-sol --effort high > "$tmp/path"
AFIRMA_LEDGER_DIR="$tmp/lotes" python3 "$skill/scripts/lote.py" task "$(cat "$tmp/path")" 123 --status review --qa-rounds 1 >/dev/null
printf "(#123) entrega de teste\n" > "$tmp/semana.md"
AFIRMA_LEDGER_DIR="$tmp/lotes" python3 "$skill/scripts/lote.py" close "$(cat "$tmp/path")" --semana "$tmp/semana.md" | grep -q '"closed":'
echo 'testes locais: ok'
