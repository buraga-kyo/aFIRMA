CREATE TABLE user_entities (
    id TEXT PRIMARY KEY,
    name TEXT UNIQUE NOT NULL,
    display_name TEXT NOT NULL
);

CREATE TABLE user_credentials (
    credential_id TEXT PRIMARY KEY,
    user_entity_user_id TEXT NOT NULL REFERENCES user_entities(id) ON DELETE CASCADE,
    public_key BYTEA NOT NULL,
    signature_count BIGINT NOT NULL,
    uv_initialized BOOLEAN NOT NULL,
    backup_eligible BOOLEAN NOT NULL,
    authenticator_transports TEXT,
    public_key_credential_type TEXT NOT NULL,
    backup_state BOOLEAN NOT NULL,
    attestation_object BYTEA,
    attestation_client_data_json BYTEA,
    created TIMESTAMPTZ,
    last_used TIMESTAMPTZ,
    label TEXT NOT NULL
);
CREATE INDEX user_credentials_por_usuario ON user_credentials (user_entity_user_id);

CREATE TABLE passkey_convite (
    resumo TEXT PRIMARY KEY,
    usuario_id INTEGER NOT NULL REFERENCES firma_identidade."Usuario"(id) ON DELETE CASCADE,
    expira_em TIMESTAMPTZ NOT NULL,
    desafio TEXT,
    desafio_expira_em TIMESTAMPTZ
);

CREATE TABLE passkey_evento (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id INTEGER NOT NULL,
    acao TEXT NOT NULL,
    ocorrido_em TIMESTAMPTZ NOT NULL DEFAULT now()
);
