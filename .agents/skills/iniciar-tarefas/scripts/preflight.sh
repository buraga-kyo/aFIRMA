#!/usr/bin/env bash
set -euo pipefail

repo="${1:-}"
if [[ -z "$repo" || ! -d "$repo/.git" && ! -f "$repo/.git" ]]; then
  echo 'uso: preflight.sh <clone-local-do-aFIRMA>' >&2
  exit 2
fi
for bin in git gh jq docker curl; do
  command -v "$bin" >/dev/null || { echo "FALTA: $bin" >&2; exit 2; }
done
remote="$(git -C "$repo" remote get-url origin)"
case "$remote" in
  *github.com:buraga-kyo/aFIRMA.git|*github.com/buraga-kyo/aFIRMA.git|*github.com/buraga-kyo/aFIRMA)
    ;;
  *) echo "REMOTO INESPERADO: $remote" >&2; exit 2 ;;
esac
gh auth status >/dev/null
default="$(gh repo view buraga-kyo/aFIRMA --json defaultBranchRef --jq '.defaultBranchRef.name')"
[[ "$default" == main ]] || { echo "BASE INESPERADA: $default" >&2; exit 2; }
git -C "$repo" rev-parse --verify refs/remotes/origin/main >/dev/null || { echo 'FALTA: origin/main local; faça git fetch origin main' >&2; exit 2; }
project="$(gh project view 6 --owner buraga-kyo --format json)"
fields="$(gh project field-list 6 --owner buraga-kyo --format json)"
jq -e '.title == "aFIRMA | Engenharia de Software"' <<<"$project" >/dev/null || { echo 'PROJECT #6 inesperado' >&2; exit 2; }
for status in 'A FAZER' 'EM ANDAMENTO' 'EM REVISÃO' 'INVALIDADO PELO QA' 'EM TESTES' 'EM PRODUÇÂO'; do
  jq -e --arg s "$status" '.fields[] | select(.name == "Status") | .options[] | select(.name == $s)' <<<"$fields" >/dev/null || { echo "STATUS AUSENTE: $status" >&2; exit 2; }
done
for file in AGENTS.md PRD.md README.md pom.xml; do
  [[ -f "$repo/$file" ]] || { echo "ARQUIVO AUSENTE: $file" >&2; exit 2; }
done
printf 'repo: %s\nremote: %s\nbase: %s\nproject: %s\n' "$repo" "$remote" "$default" "$(jq -r '.url' <<<"$project")"
printf 'git: %s\n' "$(git -C "$repo" status --short --branch | head -1)"
if [[ -x "$repo/mvnw" ]]; then
  printf 'gate-local: ./mvnw test; selecione testes focados com -Dtest=<classe>; verifique scripts pertinentes em scripts/ e frontend/\n'
else
  printf 'gate-local: wrapper Maven ausente; determine bateria pelo build atual\n'
fi
if docker compose -f "$repo/compose.dev.yaml" config --quiet >/dev/null 2>&1; then
  printf 'ambiente: compose.dev.yaml válido; antes de testar confira docker info e portas do slot\n'
else
  printf 'ambiente: Compose indisponível ou inválido; não prometa URL local\n'
fi
if [[ -d "$repo/.github/workflows" ]] && find "$repo/.github/workflows" -type f | grep -q .; then
  printf 'ci-gate: workflows encontrados:\n'
  find "$repo/.github/workflows" -type f -maxdepth 1 -print
  rg -n '^[[:space:]]*run:' "$repo/.github/workflows" || true
else
  printf 'ci-gate: nenhum workflow encontrado; merge precisa de decisão explícita sobre ausência de CI\n'
fi
