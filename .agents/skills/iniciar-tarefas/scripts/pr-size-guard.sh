#!/usr/bin/env bash
set -euo pipefail
mode="${1:-}"
tmp="$(mktemp)"; trap 'rm -f "$tmp"' EXIT
if [[ "$mode" == --pr ]]; then
  pr="${2:-}"
  [[ "$pr" =~ ^[0-9]+$ ]] || { echo 'uso: pr-size-guard.sh --pr <n>' >&2; exit 2; }
  gh pr view "$pr" --repo buraga-kyo/aFIRMA --json files --jq '.files[] | "\(.additions)\t\(.deletions)\t\(.path)"' > "$tmp" || { echo 'Arquivos do PR indisponíveis' >&2; exit 3; }
else
  repo="${1:-}" base="${2:-}" head="${3:-HEAD}"
  [[ -n "$repo" && -n "$base" ]] || { echo 'uso: pr-size-guard.sh <repo> <base-sha> [head]' >&2; exit 2; }
  [[ -z "$(git -C "$repo" status --porcelain)" ]] || { echo 'Worktree sujo; inclua ou descarte mudanças antes de medir' >&2; exit 3; }
  git -C "$repo" diff --numstat "$base...$head" > "$tmp" || { echo 'Diff indisponível' >&2; exit 3; }
fi
[[ -s "$tmp" ]] || { echo 'Sem arquivos; tamanho inconclusivo' >&2; exit 3; }
awk -F '\t' '
  $3 ~ /(^|\/)(package-lock.json|pnpm-lock.yaml|yarn.lock|mvnw|mvnw.cmd)$/ {excluded += $1+$2; next}
  $3 ~ /(^|\/)(target|build|dist|coverage)\// {excluded += $1+$2; next}
  $3 ~ /\.snap$/ {excluded += $1+$2; next}
  $1 ~ /^[0-9]+$/ && $2 ~ /^[0-9]+$/ {total += $1+$2; files++}
  END {printf "linhas revisáveis: %d; arquivos: %d; gerados excluídos: %d\n",total,files,excluded; if (total>400) print "AVISO: PR acima de 400 linhas revisáveis"}
' "$tmp"
