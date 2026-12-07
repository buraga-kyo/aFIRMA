#!/usr/bin/env bash
set -euo pipefail
wt="${1:?uso: install-worktree-hooks.sh <worktree>}"
[[ -f "$wt/.git" ]] || { echo 'Somente worktree secundário' >&2; exit 2; }
source_dir="$(cd "$(dirname "$0")/hooks" && pwd)"
old="$(git -C "$wt" config --get core.hooksPath || true)"
if [[ -n "$old" && "$old" != "$source_dir" ]]; then
  if [[ "$old" != /* ]]; then old="$(git -C "$wt" rev-parse --show-toplevel)/$old"; fi
fi
git -C "$wt" config extensions.worktreeConfig true
if [[ -n "$old" && "$old" != "$source_dir" ]]; then
  git -C "$wt" config --worktree afirma.originalHooksPath "$old"
fi
git -C "$wt" config --worktree core.hooksPath "$source_dir"
[[ "$(git -C "$wt" config --worktree --get core.hooksPath)" == "$source_dir" ]]
echo "Hooks ativos somente em $wt"
