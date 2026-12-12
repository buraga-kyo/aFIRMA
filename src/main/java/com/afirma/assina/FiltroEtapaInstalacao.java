package com.afirma.assina;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class FiltroEtapaInstalacao extends OncePerRequestFilter {
    private static final Set<String> ROTAS = Set.of(
            "/", "/institucional", "/entrar", "/instalacao", "/passkey/cadastro", "/afirma/trator",
            "/api/passkey/sessao", "/api/passkey/sair", "/api/passkey/login", "/api/passkey/login/opcoes",
            "/api/passkey/cadastro", "/api/passkey/cadastro/opcoes", "/api/passkey/cadastro/convite",
            "/api/instalacao", "/api/instalacao/estado", "/api/instalacao/reiniciar",
            "/api/instalacao/passkey", "/api/instalacao/passkey/opcoes", "/api/instalacao/chatwoot", "/api/instalacao/chatwoot/reiniciar", "/api/instalacao/whatsapp", "/api/instalacao/sms",
            "/guia-de-estilo.html", "/favicon.ico");

    @Override
    protected void doFilterInternal(HttpServletRequest pedido, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        String caminho = pedido.getServletPath();
        if (caminho.isEmpty()) caminho = "/";
        if (ROTAS.contains(caminho) || caminho.startsWith("/css/") || caminho.startsWith("/js/")
                || caminho.startsWith("/fonts/")) {
            cadeia.doFilter(pedido, resposta);
            return;
        }
        resposta.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        resposta.setContentType("text/plain;charset=UTF-8");
        resposta.getWriter().write("Este módulo está indisponível nesta etapa da instalação.");
    }
}
