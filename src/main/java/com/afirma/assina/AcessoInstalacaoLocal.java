package com.afirma.assina;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
class AcessoInstalacaoLocal {
    private final Environment ambiente;

    AcessoInstalacaoLocal(Environment ambiente) {
        this.ambiente = ambiente;
    }

    boolean permitido(HttpServletRequest pedido) {
        return ambiente.matchesProfiles("local-test") && "localhost".equals(pedido.getServerName())
                && "127.0.0.1".equals(pedido.getRemoteAddr())
                && "1".equals(pedido.getHeader("X-Afirma-Instalacao-Local"));
    }
}
