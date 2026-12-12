package com.afirma.assina;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;

@Controller
class ControleLoginPasskey {
    private final LoginPasskey login;
    private final SessaoPasskey sessoes;
    private final ConfiguracaoPasskey.OrigemPasskey origem;
    private final AcessoInstalacaoLocal acessoLocal;
    private final ServicoInstalacao instalacao;

    ControleLoginPasskey(LoginPasskey login, SessaoPasskey sessoes, ConfiguracaoPasskey.OrigemPasskey origem,
            AcessoInstalacaoLocal acessoLocal, ServicoInstalacao instalacao) {
        this.login = login;
        this.sessoes = sessoes;
        this.origem = origem;
        this.acessoLocal = acessoLocal;
        this.instalacao = instalacao;
    }

    @GetMapping("/entrar")
    String pagina(HttpServletRequest pedido, HttpServletResponse resposta) {
        resposta.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        if (pedido.getParameter("cadastro") != null) return "paginas/acesso/entrar-passkey";
        if (sessoes.buscar(pedido) != null) return "redirect:/afirma/trator";
        if (acessoLocal.permitido(pedido) && instalacao.abrirNoPrimeiroAcesso()) return "redirect:/instalacao";
        return "paginas/acesso/entrar-passkey";
    }

    @ResponseBody
    @PostMapping("/api/passkey/login/opcoes")
    ResponseEntity<String> opcoes(HttpServletRequest pedido) {
        exigirOrigem(pedido);
        var opcoes = login.iniciar(pedido);
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header(HttpHeaders.SET_COOKIE, opcoes.cookie()).contentType(MediaType.APPLICATION_JSON)
                .body(opcoes.json());
    }

    @ResponseBody
    @PostMapping(value = "/api/passkey/login", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<Void> entrar(HttpServletRequest pedido, @RequestBody String credencial) {
        exigirOrigem(pedido);
        String sessao = login.autenticar(pedido, credencial);
        return ResponseEntity.noContent().header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header(HttpHeaders.SET_COOKIE, sessao,
                        sessoes.cookie(LoginPasskey.COOKIE_DESAFIO, "", Duration.ZERO).toString()).build();
    }

    @ResponseBody
    @GetMapping("/api/passkey/sessao")
    ResponseEntity<?> sessao(HttpServletRequest pedido) {
        var acesso = sessoes.buscar(pedido);
        if (acesso == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.CACHE_CONTROL, "no-store").build();
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(Map.of("expiraEm", acesso.expiraEm().toEpochMilli()));
    }

    @ResponseBody
    @PostMapping("/api/passkey/sair")
    ResponseEntity<Void> sair(HttpServletRequest pedido) {
        exigirOrigem(pedido);
        return ResponseEntity.noContent().header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header(HttpHeaders.SET_COOKIE, sessoes.encerrar(pedido)).build();
    }

    private void exigirOrigem(HttpServletRequest pedido) {
        if (!origem.aceita(pedido.getHeader("Origin"))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Origem de acesso não autorizada");
        }
    }
}
