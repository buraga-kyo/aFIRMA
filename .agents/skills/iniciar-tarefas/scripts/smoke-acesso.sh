#!/usr/bin/env bash
set -euo pipefail
url="${1:?uso: smoke-acesso.sh <url-raiz>}"
case "$url" in http://127.0.0.1:*|http://localhost:*|https://*) ;; *) echo 'URL de teste não permitida' >&2; exit 2;; esac
status="$(curl --silent --show-error --location --max-time 10 --output /dev/null --write-out '%{http_code}' "$url")" || { echo 'Ambiente não respondeu' >&2; exit 3; }
[[ "$status" =~ ^[23][0-9][0-9]$ ]] || { echo "Ambiente respondeu HTTP $status" >&2; exit 3; }
echo "Acesso HTTP $status em $url; login e fluxo de produto ainda exigem teste manual"
