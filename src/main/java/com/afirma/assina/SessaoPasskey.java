package com.afirma.assina;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;
import org.springframework.http.ResponseCookie;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
class SessaoPasskey {
    static final String COOKIE = "afirma_passkey";
    private static final Duration DURACAO = Duration.ofHours(24);
    private final JdbcTemplate banco;
    private final ConfiguracaoPasskey.OrigemPasskey origem;

    SessaoPasskey(JdbcTemplate banco, ConfiguracaoPasskey.OrigemPasskey origem) {
        this.banco = banco;
        this.origem = origem;
    }

    String abrir(HttpServletRequest pedido, int usuario, String credencial) {
        remover(pedido);
        String segredo = SegredosAssinatura.novoSegredo();
        banco.update("""
            UPDATE "GLOBAL" SET "GlobalSessoesPasskey" =
                COALESCE((SELECT jsonb_object_agg(chave, valor) FROM jsonb_each("GlobalSessoesPasskey") AS item(chave, valor)
                          WHERE (valor->>'expira_em')::timestamptz > now()), '{}'::jsonb)
                || jsonb_build_object(CAST(? AS text),
                    jsonb_build_object('credencial_id', CAST(? AS text), 'expira_em', now()+interval '24 hours'))
            WHERE "GlobalId"=?
            """, SegredosAssinatura.resumo(segredo), credencial, usuario);
        return cookie(COOKIE, segredo, DURACAO).toString();
    }

    Acesso buscar(HttpServletRequest pedido) {
        String segredo = lerCookie(pedido, COOKIE);
        if (segredo == null) return null;
        List<Acesso> encontrados = banco.query("""
            SELECT id, (dados->>'expira_em')::timestamptz FROM (
                SELECT "GlobalId" AS id, "GlobalSessoesPasskey" -> CAST(? AS text) AS dados,
                       "GlobalPasskeysUsuario" AS credenciais FROM "GLOBAL"
            ) sessoes
            WHERE (dados->>'expira_em')::timestamptz>now() AND jsonb_exists(credenciais, dados->>'credencial_id')
            """, (linha, indice) -> new Acesso(linha.getInt(1), linha.getObject(2, OffsetDateTime.class).toInstant()),
                SegredosAssinatura.resumo(segredo));
        return encontrados.isEmpty() ? null : encontrados.getFirst();
    }

    String encerrar(HttpServletRequest pedido) {
        remover(pedido);
        return cookie(COOKIE, "", Duration.ZERO).toString();
    }

    private void remover(HttpServletRequest pedido) {
        String segredo = lerCookie(pedido, COOKIE);
        if (segredo == null) return;
        String resumo = SegredosAssinatura.resumo(segredo);
        banco.update("""
            UPDATE "GLOBAL" SET "GlobalSessoesPasskey" = "GlobalSessoesPasskey" - CAST(? AS text)
            WHERE jsonb_exists("GlobalSessoesPasskey", ?)
            """, resumo, resumo);
    }

    ResponseCookie cookie(String nome, String valor, Duration duracao) {
        boolean https = origem.endereco().startsWith("https://");
        return ResponseCookie.from(nome, valor).httpOnly(true).secure(https).sameSite("Strict")
                .path("/").maxAge(duracao).build();
    }

    static String lerCookie(HttpServletRequest pedido, String nome) {
        if (pedido.getCookies() == null) return null;
        var encontrados = Arrays.stream(pedido.getCookies()).filter(cookie -> nome.equals(cookie.getName()))
                .map(Cookie::getValue).toList();
        return encontrados.size() == 1 && encontrados.getFirst().matches("[A-Za-z0-9_-]{43}")
                ? encontrados.getFirst() : null;
    }

    record Acesso(int usuario, java.time.Instant expiraEm) {
        String identidade() { return "firma:" + usuario; }
    }
}
