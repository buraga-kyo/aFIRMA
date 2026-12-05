#!/bin/sh
set -eu

arquivo=/dados/chave-cofre-certificados
if [ ! -s "$arquivo" ]; then
    umask 077
    temporario=$(mktemp /dados/.chave-XXXXXX)
    trap 'rm -f "$temporario"' EXIT
    head -c 32 /dev/urandom | base64 > "$temporario"
    mv -f "$temporario" "$arquivo"
fi
APP_CHAVE_COFRE_CERTIFICADOS=$(cat "$arquivo")
export APP_CHAVE_COFRE_CERTIFICADOS
exec java -jar /app/afirma.jar
