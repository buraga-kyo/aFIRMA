#!/usr/bin/env bash
set -euo pipefail
pr="${1:?uso: ship-main.sh <pr> --aprovado-pelo-usuario}"
[[ "${2:-}" == --aprovado-pelo-usuario ]] || { echo 'Merge exige aprovação explícita do usuário para esta tarefa' >&2; exit 2; }
[[ "$pr" =~ ^[0-9]+$ ]] || exit 2
json="$(gh pr view "$pr" --repo buraga-kyo/aFIRMA --json state,baseRefName,headRefName,isDraft,mergeable,url)"
[[ "$(jq -r '.state' <<<"$json")" == OPEN && "$(jq -r '.baseRefName' <<<"$json")" == main && "$(jq -r '.isDraft' <<<"$json")" == false && "$(jq -r '.mergeable' <<<"$json")" == MERGEABLE ]] || { echo 'PR não elegível a merge em main' >&2; exit 3; }
checks="$(gh pr checks "$pr" --repo buraga-kyo/aFIRMA --json state 2>/dev/null || true)"
if [[ -z "$checks" || "$(jq 'length' <<<"$checks")" -eq 0 ]]; then
  [[ "${3:-}" == --sem-ci-autorizado ]] || { echo 'Sem CI: peça autorização específica e use --sem-ci-autorizado' >&2; exit 3; }
else
  jq -e 'all(.[]; .state == "SUCCESS")' <<<"$checks" >/dev/null || { echo 'CI não verde' >&2; exit 3; }
fi
gh pr merge "$pr" --repo buraga-kyo/aFIRMA --squash --delete-branch
"$(dirname "$0")/verify-merged.sh" "$pr"
