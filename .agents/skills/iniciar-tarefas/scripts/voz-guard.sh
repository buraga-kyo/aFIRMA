#!/usr/bin/env bash
set -euo pipefail
file="${1:?uso: voz-guard.sh <arquivo|->}"
if [[ "$file" == - ]]; then content="$(cat)"; else content="$(cat "$file")"; fi
fail=0
if printf '%s\n' "$content" | grep -En $'\u2014|\u2013' >&2; then echo 'Travessão em texto público' >&2; fail=1; fi
if printf '%s\n' "$content" | grep -En '/home/[^/]+/|/Users/[^/]+/|[A-Za-z]:\\Users\\|(^|[[:space:]`])~/' >&2; then echo 'Caminho privado em texto público' >&2; fail=1; fi
if printf '%s\n' "$content" | grep -Ein 'foi pedido pelo usuário|a pedido do usuário|corrigindo o comentário anterior|como (um |uma )?(modelo|assistente|ia)|conforme solicitado' >&2; then echo 'Frase de assistente em texto público' >&2; fail=1; fi
if (( fail )); then exit 2; fi
if printf '%s\n' "$content" | grep -Eiq 'idempotent|determinist|granularidade|fallback|handoff|flaky|ortogonal'; then
  echo 'Aviso: confira se o jargão combina com o texto público' >&2
fi
echo 'voz: ok'
