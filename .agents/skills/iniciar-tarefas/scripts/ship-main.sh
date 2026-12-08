#!/usr/bin/env bash
set -euo pipefail
pr="${1:?uso: ship-main.sh <pr> --aprovado-pelo-usuario}"
[[ "${2:-}" == --aprovado-pelo-usuario ]] || { echo 'Merge exige aprovação explícita do usuário para esta tarefa' >&2; exit 2; }
[[ "$pr" =~ ^[0-9]+$ ]] || exit 2
json="$(gh pr view "$pr" --repo buraga-kyo/aFIRMA --json state,baseRefName,headRefOid,isDraft,mergeable,url,title)"
[[ "$(jq -r '.state' <<<"$json")" == OPEN && "$(jq -r '.baseRefName' <<<"$json")" == main && "$(jq -r '.isDraft' <<<"$json")" == false && "$(jq -r '.mergeable' <<<"$json")" == MERGEABLE ]] || { echo 'PR não elegível a merge em main' >&2; exit 3; }
checks="$(gh pr checks "$pr" --repo buraga-kyo/aFIRMA --json name,state 2>/dev/null || true)"
if [[ -z "$checks" || "$(jq 'length' <<<"$checks")" -eq 0 ]]; then
  [[ "${3:-}" == --sem-ci-autorizado ]] || { echo 'Sem CI: peça autorização específica e use --sem-ci-autorizado' >&2; exit 3; }
else
  jq -e 'any(.[]; .name == "Verificações do aFIRMA" and .state == "SUCCESS") and all(.[]; .state == "SUCCESS" or (.name == "Publicar imagem" and .state == "SKIPPED"))' <<<"$checks" >/dev/null || { echo 'CI não verde' >&2; exit 3; }
fi
temporario="$(mktemp -d)"
trap 'rm -rf "$temporario"' EXIT
gh api --paginate "repos/buraga-kyo/aFIRMA/pulls/$pr/commits" --jq '.[].commit.message | @base64' > "$temporario/commits"
while IFS= read -r codificada; do
  mensagem="$(printf '%s' "$codificada" | base64 --decode)"
  printf '%s\n' "$mensagem" | git interpret-trailers --parse | sed -n '/^[Cc]o-authored-by:/p' >> "$temporario/coautores"
  printf '%s\n\n' "$mensagem" | sed '/^[Cc]o-authored-by:/d' >> "$temporario/corpo"
done < "$temporario/commits"
[[ -s "$temporario/coautores" ]] || { echo 'PR sem trailer de coautoria' >&2; exit 3; }
sort -fu "$temporario/coautores" >> "$temporario/corpo"
gh pr merge "$pr" --repo buraga-kyo/aFIRMA --squash --delete-branch \
  --match-head-commit "$(jq -r '.headRefOid' <<<"$json")" \
  --subject "$(jq -r '.title' <<<"$json") (#$pr)" --body-file "$temporario/corpo"
"$(dirname "$0")/verify-merged.sh" "$pr"
