#!/usr/bin/env bash
set -euo pipefail
pr="${1:?uso: verify-merged.sh <pr>}"
[[ "$pr" =~ ^[0-9]+$ ]] || exit 2
json="$(gh pr view "$pr" --repo buraga-kyo/aFIRMA --json state,mergedAt,baseRefName,mergeCommit,url)"
[[ "$(jq -r '.state' <<<"$json")" == MERGED && "$(jq -r '.baseRefName' <<<"$json")" == main && "$(jq -r '.mergedAt' <<<"$json")" != null ]] || { echo 'PR não mergeado em main' >&2; exit 3; }
sha="$(jq -r '.mergeCommit.oid // empty' <<<"$json")"
[[ -n "$sha" ]] || { echo 'Merge sem SHA verificável' >&2; exit 3; }
gh api "repos/buraga-kyo/aFIRMA/commits/$sha" --jq '.sha' | grep -Fx "$sha" >/dev/null || { echo 'Commit do merge não encontrado no repositório' >&2; exit 3; }
relation="$(gh api "repos/buraga-kyo/aFIRMA/compare/$sha...main" --jq .status)"
[[ "$relation" == ahead || "$relation" == identical ]] || { echo "Commit não é ancestral de main: $relation" >&2; exit 3; }
echo "$(jq -r '.url' <<<"$json") $sha"
