package com.afirma.assina;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.server.ResponseStatusException;

final class FiltroSessaoPasskey extends OncePerRequestFilter {
    static final String IDENTIDADE = FiltroSessaoPasskey.class.getName() + ".identidade";
    private static final Set<String> LEITURAS = Set.of("GET", "HEAD", "OPTIONS");
    private static final List<String> ADMINISTRATIVAS = List.of("/api/envelopes", "/api/assineai",
            "/api/regras-negocio", "/api/advai", "/api/firma", "/api/pdfs", "/api/relacionamento", "/api/chat",
            "/api/canais/oficiais", "/api/blockchain");
    private final SessaoPasskey sessoes;
    private final ConfiguracaoPasskey.OrigemPasskey origem;
    private final PilotoPasskey piloto;
    private final IdentidadeAssineai identidades;

    FiltroSessaoPasskey(SessaoPasskey sessoes, ConfiguracaoPasskey.OrigemPasskey origem,
            PilotoPasskey piloto, IdentidadeAssineai identidades) {
        this.sessoes = sessoes;
        this.origem = origem;
        this.piloto = piloto;
        this.identidades = identidades;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest pedido) {
        String caminho = pedido.getServletPath();
        return !piloto.ativo() || pedido.getHeader("Authorization") != null || pedido.getHeader("X-API-Key") != null
                || caminho.equals("/api/firma/logout") || caminho.startsWith("/api/firma/v1/") || caminho.startsWith("/api/chat/interno/")
                || caminho.equals("/api/canais/oficiais/webhook")
                || ADMINISTRATIVAS.stream().noneMatch(prefixo -> caminho.equals(prefixo) || caminho.startsWith(prefixo + "/"));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest pedido, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        var acesso = sessoes.buscar(pedido);
        resposta.setHeader("Cache-Control", "no-store");
        if (acesso == null) {
            cadeia.doFilter(pedido, resposta);
            return;
        }
        if (!LEITURAS.contains(pedido.getMethod()) && !origem.aceita(pedido.getHeader("Origin"))) {
            resposta.setStatus(403);
            return;
        }
        try {
            identidades.empresaParaAdministrar(acesso.identidade());
        } catch (ResponseStatusException erro) {
            resposta.setStatus(erro.getStatusCode().value());
            return;
        }
        var anterior = SecurityContextHolder.getContext();
        var contexto = SecurityContextHolder.createEmptyContext();
        var permissoes = new ArrayList<SimpleGrantedAuthority>();
        permissoes.add(new SimpleGrantedAuthority("SCOPE_pdf.sign"));
        if (identidades.administraTudo(acesso.usuario())) {
            permissoes.add(new SimpleGrantedAuthority("SCOPE_chat.manage"));
            permissoes.add(new SimpleGrantedAuthority("SCOPE_chat.use"));
        }
        contexto.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(acesso.identidade(), null, permissoes));
        pedido.setAttribute(IDENTIDADE, acesso.identidade());
        SecurityContextHolder.setContext(contexto);
        try {
            cadeia.doFilter(pedido, resposta);
        } finally {
            SecurityContextHolder.setContext(anterior);
            pedido.removeAttribute(IDENTIDADE);
        }
    }
}
