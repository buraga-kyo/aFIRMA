#!/usr/bin/env bash
set -euo pipefail
repo="${1:-}" base="${2:-}" out="${3:-}"
[[ -n "$repo" && -n "$base" && -n "$out" ]] || { echo 'uso: review-package.sh <repo> <base-sha> <arquivo>' >&2; exit 2; }
[[ -z "$(git -C "$repo" status --porcelain)" ]] || { echo "Worktree sujo; inclua ou descarte mudanças antes de medir/revisar" >&2; exit 3; }
git -C "$repo" rev-parse --verify "$base^{commit}" >/dev/null
[[ "$(git -C "$repo" rev-parse "$base")" != "$(git -C "$repo" rev-parse HEAD)" ]] || { echo 'ERRO: diff vazio' >&2; exit 3; }
mkdir -p "$(dirname "$out")"
{
  printf '# Revisão aFIRMA\n\nBase: %s\nHead: %s\n\n## Commits\n\n' "$base" "$(git -C "$repo" rev-parse HEAD)"
  git -C "$repo" log --oneline "$base..HEAD"
  printf '\n## Resumo\n\n'
  git -C "$repo" diff --stat "$base..HEAD"
  printf '\n## Diff\n\n'
  git -C "$repo" diff -U10 "$base..HEAD" -- . ':(exclude)**/package-lock.json' ':(exclude)**/pnpm-lock.yaml' ':(exclude)**/target/**' ':(exclude)**/build/**' ':(exclude)**/dist/**' ':(exclude)**/coverage/**' ':(exclude)**/*.snap' ':(exclude)**/*.generated.*' ':(exclude)**/*.min.js' ':(exclude)**/*.min.css'
} >"$out"
printf '%s\n' "$out"
