package com.afirma.assina;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
class AcessoGlobal {
    private final JdbcTemplate banco;

    AcessoGlobal(JdbcTemplate banco) {
        this.banco = banco;
    }

    void emitirConvite(int usuario, String resumo, int minutos, boolean unico) {
        banco.update("""
            UPDATE "GLOBAL" SET "GlobalConvitesPasskey" =
                COALESCE((SELECT jsonb_object_agg(chave, valor) FROM jsonb_each("GlobalConvitesPasskey") AS item(chave, valor)
                          WHERE (valor->>'expira_em')::timestamptz > now()), '{}'::jsonb)
                || jsonb_build_object(CAST(? AS text),
                    jsonb_build_object('expira_em', now() + make_interval(mins => ?), 'por_email', ?))
            WHERE "GlobalId"=?
            """, resumo, minutos, unico, usuario);
    }

    void excluirConvite(String resumo) {
        banco.update("""
            UPDATE "GLOBAL" SET "GlobalConvitesPasskey" = "GlobalConvitesPasskey" - CAST(? AS text)
            WHERE jsonb_exists("GlobalConvitesPasskey", ?)
            """, resumo, resumo);
    }

    void registrarEvento(int usuario, String acao) {
        banco.update("""
            UPDATE "GLOBAL" SET "GlobalEventosPasskey" = "GlobalEventosPasskey"
                || jsonb_build_array(jsonb_build_object('acao', CAST(? AS text), 'ocorrido_em', now()))
            WHERE "GlobalId"=?
            """, acao, usuario);
    }
}
