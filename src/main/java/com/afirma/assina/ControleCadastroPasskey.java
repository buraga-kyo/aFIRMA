package com.afirma.assina;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;

@Controller
class ControleCadastroPasskey {
    private final CadastroPasskey cadastro;
    private final ConvitePasskeyEmail convites;
    private final ConfiguracaoPasskey.OrigemPasskey origem;

    ControleCadastroPasskey(CadastroPasskey cadastro, ConvitePasskeyEmail convites, ConfiguracaoPasskey.OrigemPasskey origem) {
        this.cadastro = cadastro;
        this.convites = convites;
        this.origem = origem;
    }

    @GetMapping("/passkey/cadastro")
    String pagina(jakarta.servlet.http.HttpServletResponse resposta) {
        resposta.setHeader("Cache-Control", "no-store");
        return "paginas/acesso/cadastrar-passkey";
    }

    @ResponseBody
    @PostMapping(value = "/api/passkey/cadastro/convite", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<Void> solicitarConvite(@RequestHeader(name = "Origin", required = false) String origemPedido,
            @RequestBody Email pedido) {
        conferirOrigem(origemPedido);
        convites.solicitar(pedido.email());
        return ResponseEntity.accepted().header("Cache-Control", "no-store").build();
    }

    @ResponseBody
    @PostMapping(value = "/api/passkey/cadastro/opcoes", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<String> opcoes(@RequestHeader(name = "Origin", required = false) String origemPedido,
            @RequestBody Convite convite) {
        conferirOrigem(origemPedido);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON)
                .header("Cache-Control", "no-store").body(cadastro.opcoes(convite.convite()));
    }

    @ResponseBody
    @PostMapping(value = "/api/passkey/cadastro", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<Void> cadastrar(@RequestHeader(name = "Origin", required = false) String origemPedido,
            @RequestBody Pedido pedido) {
        conferirOrigem(origemPedido);
        if (pedido.credencial() == null || !pedido.credencial().isObject()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe a passkey");
        }
        cadastro.cadastrar(pedido.convite(), pedido.credencial().toString());
        return ResponseEntity.noContent().header("Cache-Control", "no-store").build();
    }

    private void conferirOrigem(String origemPedido) {
        if (!origem.aceita(origemPedido)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Origem de cadastro não autorizada");
        }
    }

    record Email(String email) {}
    record Convite(String convite) {}
    record Pedido(String convite, tools.jackson.databind.JsonNode credencial) {}
}
