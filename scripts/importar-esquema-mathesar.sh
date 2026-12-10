#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")/.."
origem=(docker compose -f compose.dev.yaml)
destino=(docker compose -f compose.mathesar.yaml)
copia=$(mktemp)
trap 'unlink "$copia"' EXIT

"${origem[@]}" exec -T postgres pg_dump -U afirma_dev -d afirma_dev \
  --schema-only --no-owner --no-privileges --format=custom > "$copia"

"${destino[@]}" up -d --wait postgres
"${destino[@]}" exec -T postgres createdb -U mathesar afirma_catalogo
"${destino[@]}" exec -T postgres pg_restore -U mathesar -d afirma_catalogo \
  --single-transaction --exit-on-error --no-owner --no-privileges < "$copia" || {
    "${destino[@]}" exec -T postgres dropdb -U mathesar afirma_catalogo
    exit 1
  }
"${destino[@]}" up -d mathesar
