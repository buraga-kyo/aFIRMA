CREATE TABLE IF NOT EXISTS "GLOBAL" (
    "GlobalId" integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    "GlobalNomeUsuario" varchar(50) NOT NULL CHECK (btrim("GlobalNomeUsuario") <> ''),
    "GlobalSobrenomeUsuario" varchar(50) NOT NULL CHECK (btrim("GlobalSobrenomeUsuario") <> ''),
    "GlobalEmailUsuario" varchar(200) NOT NULL CHECK (btrim("GlobalEmailUsuario") <> ''),
    "GlobalUsuarioLogin" varchar(150),
    "GlobalIdentificadorWebAuthn" text UNIQUE,
    "GlobalServicosInstalacao" jsonb NOT NULL DEFAULT '{}'::jsonb,
    "GlobalPasskeysUsuario" jsonb NOT NULL DEFAULT '{}'::jsonb,
    "GlobalConvitesPasskey" jsonb NOT NULL DEFAULT '{}'::jsonb,
    "GlobalDesafiosLogin" jsonb NOT NULL DEFAULT '{}'::jsonb,
    "GlobalSessoesPasskey" jsonb NOT NULL DEFAULT '{}'::jsonb,
    "GlobalEventosPasskey" jsonb NOT NULL DEFAULT '[]'::jsonb,
    "GlobalUsuarioSms" varchar(63),
    "GlobalSenhaSms" bytea,
    CHECK (jsonb_typeof("GlobalPasskeysUsuario") = 'object')
);
@@

ALTER TABLE "GLOBAL" ADD COLUMN IF NOT EXISTS "GlobalUsuarioSms" varchar(63);
@@

DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM pg_attribute
        WHERE attrelid = '"GLOBAL"'::regclass AND attname = 'GlobalCredencialSms' AND NOT attisdropped
    ) THEN
        ALTER TABLE "GLOBAL" RENAME COLUMN "GlobalCredencialSms" TO "GlobalSenhaSms";
        UPDATE "GLOBAL"
        SET "GlobalUsuarioSms" = COALESCE("GlobalServicosInstalacao"->'sms'->>'identificador', "GlobalUsuarioLogin")
        WHERE "GlobalSenhaSms" IS NOT NULL;
    END IF;
END;
$$;
@@

CREATE UNIQUE INDEX IF NOT EXISTS "GlobalEmailUsuarioUnico"
    ON "GLOBAL" (lower(btrim("GlobalEmailUsuario")));
@@

COMMENT ON COLUMN "GLOBAL"."GlobalPasskeysUsuario" IS
    'Credenciais públicas indexadas pelo identificador WebAuthn dentro do registro do usuário.';
@@

-- As visões adaptam o armazenamento da GLOBAL aos repositórios WebAuthn do Spring.
CREATE OR REPLACE VIEW user_entities AS
SELECT "GlobalIdentificadorWebAuthn" AS id, 'firma:' || "GlobalId" AS name,
       "GlobalNomeUsuario" || ' ' || "GlobalSobrenomeUsuario" AS display_name
FROM "GLOBAL" WHERE "GlobalIdentificadorWebAuthn" IS NOT NULL;
@@

CREATE OR REPLACE FUNCTION gravar_entidade_webauthn() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN
        UPDATE "GLOBAL" SET "GlobalIdentificadorWebAuthn" = NULL, "GlobalPasskeysUsuario" = '{}'::jsonb
        WHERE "GlobalIdentificadorWebAuthn" = OLD.id;
        RETURN OLD;
    END IF;
    UPDATE "GLOBAL" SET "GlobalIdentificadorWebAuthn" = NEW.id
    WHERE 'firma:' || "GlobalId" = NEW.name;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Usuário WebAuthn inexistente';
    END IF;
    RETURN NEW;
END;
$$;
@@

CREATE OR REPLACE TRIGGER entidade_webauthn_gravada INSTEAD OF INSERT OR UPDATE OR DELETE ON user_entities
FOR EACH ROW EXECUTE FUNCTION gravar_entidade_webauthn();
@@

CREATE OR REPLACE VIEW user_credentials AS
SELECT chave AS credential_id, "GlobalIdentificadorWebAuthn" AS user_entity_user_id,
       (dados->>'public_key')::bytea AS public_key, (dados->>'signature_count')::bigint AS signature_count,
       (dados->>'uv_initialized')::boolean AS uv_initialized, (dados->>'backup_eligible')::boolean AS backup_eligible,
       dados->>'authenticator_transports' AS authenticator_transports,
       dados->>'public_key_credential_type' AS public_key_credential_type,
       (dados->>'backup_state')::boolean AS backup_state, (dados->>'attestation_object')::bytea AS attestation_object,
       (dados->>'attestation_client_data_json')::bytea AS attestation_client_data_json,
       (dados->>'created')::timestamptz AS created, (dados->>'last_used')::timestamptz AS last_used,
       dados->>'label' AS label
FROM "GLOBAL" CROSS JOIN LATERAL jsonb_each("GlobalPasskeysUsuario") AS credencial(chave, dados);
@@

CREATE OR REPLACE FUNCTION gravar_credencial_webauthn() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN
        UPDATE "GLOBAL" SET "GlobalPasskeysUsuario" = "GlobalPasskeysUsuario" - OLD.credential_id
        WHERE "GlobalIdentificadorWebAuthn" = OLD.user_entity_user_id;
        RETURN OLD;
    END IF;
    UPDATE "GLOBAL" SET "GlobalPasskeysUsuario" = jsonb_set("GlobalPasskeysUsuario", ARRAY[NEW.credential_id],
        to_jsonb(NEW) - 'credential_id' - 'user_entity_user_id')
    WHERE "GlobalIdentificadorWebAuthn" = NEW.user_entity_user_id;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Titular da passkey inexistente';
    END IF;
    RETURN NEW;
END;
$$;
@@

CREATE OR REPLACE TRIGGER credencial_webauthn_gravada INSTEAD OF INSERT OR UPDATE OR DELETE ON user_credentials
FOR EACH ROW EXECUTE FUNCTION gravar_credencial_webauthn();
@@
