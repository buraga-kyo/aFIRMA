CREATE TABLE passkey_desafio_login (
    resumo TEXT PRIMARY KEY,
    desafio TEXT NOT NULL,
    expira_em TIMESTAMPTZ NOT NULL
);
CREATE INDEX passkey_desafio_login_expiracao ON passkey_desafio_login (expira_em);

CREATE TABLE passkey_sessao (
    resumo TEXT PRIMARY KEY,
    usuario_id INTEGER NOT NULL REFERENCES firma_identidade."Usuario"(id) ON DELETE CASCADE,
    credencial_id TEXT NOT NULL REFERENCES user_credentials(credential_id) ON DELETE CASCADE,
    expira_em TIMESTAMPTZ NOT NULL
);
CREATE INDEX passkey_sessao_expiracao ON passkey_sessao (expira_em);
CREATE INDEX passkey_sessao_credencial ON passkey_sessao (credencial_id);
