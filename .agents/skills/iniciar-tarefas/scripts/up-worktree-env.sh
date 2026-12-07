#!/usr/bin/env bash
set -euo pipefail
wt="${1:?uso: up-worktree-env.sh <worktree> <slot>}"
slot="${2:?slot 1..9 obrigatório}"
[[ "$slot" =~ ^[1-9]$ ]] || { echo 'slot deve ser 1..9' >&2; exit 2; }
[[ -f "$wt/compose.dev.yaml" ]] || { echo 'compose.dev.yaml ausente' >&2; exit 2; }
command -v docker >/dev/null || { echo 'docker ausente' >&2; exit 2; }
command -v flock >/dev/null || { echo 'flock ausente' >&2; exit 2; }
slot_file="${TMPDIR:-/tmp}/afirma-slot-$slot.path"
exec 9>"${TMPDIR:-/tmp}/afirma-slot-$slot.lock"
flock -n 9 || { echo 'Slot em preparação por outra sessão' >&2; exit 3; }
if [[ -s "$slot_file" && "$(cat "$slot_file")" != "$(cd "$wt" && pwd)" ]]; then
  echo "Slot $slot pertence a outro worktree; desligue-o primeiro" >&2; exit 3
fi
project="afirma-teste-$slot"
export AFIRMA_DEV_PORTA="$((8080 + slot))"
export AFIRMA_DEV_PORTA_MAILPIT="$((8024 + slot))"
export AFIRMA_DEV_PORTA_WAHA="$((3000 + slot))"
docker compose -p "$project" -f "$wt/compose.dev.yaml" config --quiet
printf '%s\n' "$(cd "$wt" && pwd)" > "$slot_file"
docker compose -p "$project" -f "$wt/compose.dev.yaml" up -d --build
printf 'Projeto: %s\nCandidata URL: http://127.0.0.1:%s/\nMailpit: http://127.0.0.1:%s/\nWAHA: http://127.0.0.1:%s/dashboard\n' "$project" "$AFIRMA_DEV_PORTA" "$AFIRMA_DEV_PORTA_MAILPIT" "$AFIRMA_DEV_PORTA_WAHA"
docker compose -p "$project" -f "$wt/compose.dev.yaml" ps
if ! curl --fail --silent --show-error --max-time 5 --output /dev/null "http://127.0.0.1:${AFIRMA_DEV_PORTA}/"; then
  echo 'URL não respondeu; não entregue como ambiente vivo. Inspecione logs e portas.' >&2
  exit 3
fi
