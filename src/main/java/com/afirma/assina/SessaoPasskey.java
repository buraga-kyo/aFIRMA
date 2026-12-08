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
        banco.update("DELETE FROM passkey_sessao WHERE expira_em<=now()");
        String segredo = SegredosAssinatura.novoSegredo();
        banco.update("""
            INSERT INTO passkey_sessao(resumo, usuario_id, credencial_id, expira_em)
            VALUES (?, ?, ?, now()+interval '24 hours')
            """, SegredosAssinatura.resumo(segredo), usuario, credencial);
        return cookie(COOKIE, segredo, DURACAO).toString();
    }

    Acesso buscar(HttpServletRequest pedido) {
        String segredo = lerCookie(pedido, COOKIE);
        if (segredo == null) return null;
        List<Acesso> encontrados = banco.query("""
            SELECT s.usuario_id,s.expira_em FROM passkey_sessao s
            JOIN firma_identidade."Usuario" u ON u.id=s.usuario_id
            JOIN firma."Cliente" c ON c.id=u."UsuarioClienteId"
            WHERE s.resumo=? AND s.expira_em>now() AND NOT COALESCE(u."UsuarioBloqueado", false)
              AND COALESCE(c."ClienteStatus", true)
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
        if (segredo != null) banco.update("DELETE FROM passkey_sessao WHERE resumo=?", SegredosAssinatura.resumo(segredo));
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
