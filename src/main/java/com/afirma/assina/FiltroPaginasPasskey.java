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
@Order(Ordered.HIGHEST_PRECEDENCE + 24)
class FiltroPaginasPasskey extends OncePerRequestFilter {
    private static final Set<String> PAGINAS = Set.of("/afirma/trator", "/afirma/regras-de-negocio", "/assineai/trator",
            "/assineai/modelos-email", "/assineai/pagina-assinatura", "/assineai/inventor",
            "/assineai/inventor/configuracao", "/assinatura", "/assinatura/documentos", "/preparar-assinaturas",
            "/empresa", "/firma", "/firma-chat/trator", "/chat", "/chat/canais", "/chat/gestao", "/advai",
            "/sistema", "/talkative/trator");
    private final SessaoPasskey sessoes;
    private final PilotoPasskey piloto;

    FiltroPaginasPasskey(SessaoPasskey sessoes, PilotoPasskey piloto) {
        this.sessoes = sessoes;
        this.piloto = piloto;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest pedido) {
        return !piloto.ativo() || !PAGINAS.contains(pedido.getServletPath());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest pedido, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        resposta.setHeader("Cache-Control", "no-store");
        if (sessoes.buscar(pedido) == null) {
            resposta.sendRedirect("/entrar");
            return;
        }
        cadeia.doFilter(pedido, resposta);
    }
}
