#!/usr/bin/env bash
set -euo pipefail

destino=(-h mathesar-postgres -U mathesar)
export PGPASSWORD="$MATHESAR_POSTGRES_SENHA"
existe=$(psql "${destino[@]}" -d postgres -Atc "SELECT 1 FROM pg_database WHERE datname = 'afirma_catalogo'")
if [[ "$existe" == 1 ]]; then
  exit 0
fi

copia=$(mktemp)
trap 'rm -f "$copia"' EXIT
PGPASSWORD=afirma-dev-postgres pg_dump -h postgres -U afirma_dev -d afirma_dev \
  --schema-only --no-owner --no-privileges --format=custom > "$copia"
createdb "${destino[@]}" afirma_catalogo
if ! pg_restore "${destino[@]}" -d afirma_catalogo \
    --single-transaction --exit-on-error --no-owner --no-privileges "$copia"; then
  dropdb "${destino[@]}" afirma_catalogo
  exit 1
fi
