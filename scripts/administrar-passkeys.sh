#!/usr/bin/env bash
set -euo pipefail
acao="${1:-}"
usuario="${2:-}"
credencial="${3:-}"
if [[ ! "$usuario" =~ ^[1-9][0-9]{0,9}$ ]]; then
  echo 'Uso: administrar-passkeys.sh emitir|recuperar|listar|revogar <usuario-id> [credencial-id]' >&2
  exit 2
fi

case "$acao" in
  emitir|recuperar)
    : "${APP_PASSKEY_ORIGEM:?Informe a origem da aFIRMA}"
    convite=$(openssl rand -base64 32 | tr '+/' '-_' | tr -d '=')
    resumo=$(printf '%s' "$convite" | openssl dgst -sha256 -r | cut -d ' ' -f1)
    recuperar=false
    if [[ "$acao" == recuperar ]]; then recuperar=true; fi
    criada=$(psql -X -qAt -v ON_ERROR_STOP=1 -v usuario="$usuario" -v resumo="$resumo" -v recuperar="$recuperar" <<'SQL'
BEGIN;
SELECT u.id AS elegivel FROM firma_identidade."Usuario" u
JOIN firma."Cliente" c ON c.id=u."UsuarioClienteId"
WHERE u.id=:'usuario' AND NOT COALESCE(u."UsuarioBloqueado", false)
  AND COALESCE(c."ClienteStatus", true)
FOR UPDATE OF u \gset
DELETE FROM user_entities WHERE name='firma:' || :'elegivel' AND :'recuperar'::boolean;
DELETE FROM passkey_convite WHERE usuario_id=:'elegivel';
INSERT INTO passkey_convite(resumo, usuario_id, expira_em)
VALUES (:'resumo', :'elegivel', now()+interval '15 minutes') RETURNING usuario_id;
INSERT INTO passkey_evento(usuario_id, acao)
VALUES (:'elegivel', CASE WHEN :'recuperar'::boolean THEN 'RECUPERACAO' ELSE 'CONVITE_EMITIDO' END);
COMMIT;
SQL
)
    [[ "$criada" == "$usuario" ]]
    printf '%s/passkey/cadastro#convite=%s\n' "${APP_PASSKEY_ORIGEM%/}" "$convite"
    ;;
  listar)
    psql -X -v ON_ERROR_STOP=1 -v usuario="$usuario" <<'SQL'
SELECT credential_id, label, created, last_used
FROM user_credentials c JOIN user_entities u ON u.id=c.user_entity_user_id
WHERE u.name='firma:' || :'usuario' ORDER BY created;
SQL
    ;;
  revogar)
    [[ "$credencial" =~ ^[A-Za-z0-9_-]{1,1400}$ ]] || { echo 'Informe o identificador da credencial' >&2; exit 2; }
    psql -X -v ON_ERROR_STOP=1 -v usuario="$usuario" -v credencial="$credencial" <<'SQL'
WITH removida AS (
  DELETE FROM user_credentials c USING user_entities u
  WHERE u.id=c.user_entity_user_id AND u.name='firma:' || :'usuario'
    AND c.credential_id=:'credencial' RETURNING c.credential_id
)
INSERT INTO passkey_evento(usuario_id, acao)
SELECT :'usuario', 'REVOGADA' FROM removida;
SQL
    ;;
  *) echo 'Ação inválida' >&2; exit 2 ;;
esac
