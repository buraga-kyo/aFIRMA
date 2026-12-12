#!/bin/sh
set -eu

# O Docker apresenta o gateway da rede como origem da porta publicada no host.
gateway=$(ip route | awk '$1 == "default" && $2 == "via" { print $3; exit }')
{
    printf 'geo $afirma_instalacao_local {\n    default 0;\n    127.0.0.1 1;\n    ::1 1;\n'
    if [ -n "$gateway" ]; then
        printf '    %s 1;\n' "$gateway"
    fi
    printf '}\n'
} > /etc/nginx/conf.d/00-afirma-instalacao-local.conf
