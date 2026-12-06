CREATE TABLE regra_negocio (
    id uuid PRIMARY KEY,
    empresa_id bigint NOT NULL,
    chave text NOT NULL,
    nome text NOT NULL,
    rascunho text NOT NULL,
    revisao bigint NOT NULL DEFAULT 1,
    UNIQUE (empresa_id, chave)
);

CREATE TABLE regra_negocio_publicacao (
    id uuid PRIMARY KEY,
    regra_id uuid NOT NULL REFERENCES regra_negocio(id),
    versao bigint NOT NULL,
    bpmn text NOT NULL,
    publicado_por text NOT NULL,
    publicado_em timestamptz NOT NULL DEFAULT clock_timestamp(),
    UNIQUE (regra_id, versao)
);

ALTER TABLE envelope_assinatura
    ADD COLUMN regra_publicacao_id uuid REFERENCES regra_negocio_publicacao(id);
