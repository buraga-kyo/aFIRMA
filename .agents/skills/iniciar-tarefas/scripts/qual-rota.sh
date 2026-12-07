#!/usr/bin/env bash
set -euo pipefail
repo="${1:?uso: qual-rota.sh <repo> <fragmento-da-rota>}"
fragment="${2:?fragmento obrigatório}"
[[ -d "$repo/src" ]] || { echo 'Fonte Java ausente' >&2; exit 2; }
command -v rg >/dev/null || { echo 'rg ausente' >&2; exit 2; }
set +e
matches="$(rg -n -F "$fragment" "$repo/src/main" 2>&1)"
rc=$?
set -e
case "$rc" in
  0) printf '%s\n' "$matches" ;;
  1) echo "Não encontrei '$fragment' em src/main; isso não prova ausência de rota em proxy ou serviço externo" ;;
  *) echo "Busca falhou: $matches" >&2; exit 3 ;;
esac
