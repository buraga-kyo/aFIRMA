package com.afirma.assina;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.web.server.ResponseStatusException;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class ContasServicosInstalacaoChatwootTest {
    @Test
    void distingueCadastroIndisponivelDeLoginConfirmado() throws Exception {
        var contaCriada = new AtomicBoolean();
        var cadastroDisponivel = new AtomicBoolean();
        var emailRecusado = new AtomicBoolean();
        var servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/installation/onboarding", pedido -> {
            try (pedido) {
                if (!cadastroDisponivel.get()) {
                    pedido.getResponseHeaders().set("Location", "/");
                    pedido.sendResponseHeaders(302, -1);
                } else if ("POST".equals(pedido.getRequestMethod())) {
                    contaCriada.set(!emailRecusado.get());
                    pedido.getResponseHeaders().set("Location", "/");
                    pedido.sendResponseHeaders(302, -1);
                } else {
                    byte[] formulario = """
                        <form method="post" action="/installation/onboarding">
                          <input type="hidden" name="authenticity_token" value="teste">
                          %s
                        </form>
                        """.formatted(emailRecusado.get() ? "<div class='bg-red-500'>Email is invalid</div>" : "")
                            .getBytes(StandardCharsets.UTF_8);
                    pedido.sendResponseHeaders(200, formulario.length);
                    pedido.getResponseBody().write(formulario);
                }
            }
        });
        servidor.createContext("/auth/sign_in", pedido -> {
            try (pedido) {
                if (contaCriada.get() && "application/json".equals(pedido.getRequestHeaders().getFirst("Accept"))) {
                    pedido.getResponseHeaders().set("access-token", "token-ficticio");
                    pedido.sendResponseHeaders(200, -1);
                } else {
                    pedido.sendResponseHeaders(401, -1);
                }
            }
        });
        servidor.start();
        try {
            var contas = new ContasServicosInstalacao("", "", "http://127.0.0.1:" + servidor.getAddress().getPort(),
                    "", "", "", new ObjectMapper());
            var cadastro = new ServicoInstalacao.Cadastro("Ana", "Teste", "ana@example.test", "ana");
            var falha = contas.criar("chatwoot", cadastro, "senha-ficticia");
            assertEquals("BLOQUEADO", falha.estado());
            assertTrue(falha.motivo().contains("não abriu o cadastro inicial e recusou o login"));
            assertFalse(contaCriada.get());

            cadastroDisponivel.set(true);
            var senhaIncompativel = contas.criar("chatwoot", cadastro, "senha-sem-maiuscula-123!");
            assertEquals("BLOQUEADO", senhaIncompativel.estado());
            assertTrue(senhaIncompativel.motivo().contains("maiúscula, minúscula, número e símbolo"));
            assertFalse(contaCriada.get());

            emailRecusado.set(true);
            var emailInvalido = contas.criar("chatwoot", cadastro, "Senha-Ficticia-123!");
            assertEquals("BLOQUEADO", emailInvalido.estado());
            assertTrue(emailInvalido.motivo().contains("recusou o e-mail"));
            assertFalse(contaCriada.get());

            emailRecusado.set(false);
            assertEquals("PRONTO", contas.criar("chatwoot", cadastro, "Senha-Ficticia-123!").estado());
            assertTrue(contaCriada.get());
        } finally {
            servidor.stop(0);
        }
    }

    @Test
    void retornaSomenteOrganizacoesAtivasAdministradas() throws Exception {
        var encerrou = new AtomicBoolean();
        var administrador = new AtomicBoolean(true);
        var servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/auth/sign_in", pedido -> {
            try (pedido) {
                String papel = administrador.get() ? "administrator" : "agent";
                byte[] corpo = """
                    {"data":{"id":7,"accounts":[
                      {"id":1,"name":"Equipe Norte","role":"%s","status":"active"},
                      {"id":2,"name":"Equipe Sul","role":"%s","status":"active"},
                      {"id":3,"name":"Equipe Leste","role":"agent","status":"active"},
                      {"id":4,"name":"Equipe Oeste","role":"administrator","status":"suspended"}
                    ]}}
                    """.formatted(papel, papel).getBytes(StandardCharsets.UTF_8);
                pedido.getResponseHeaders().set("access-token", "sessao-ficticia");
                pedido.getResponseHeaders().set("client", "cliente-teste");
                pedido.getResponseHeaders().set("uid", "ana@example.test");
                pedido.sendResponseHeaders(200, corpo.length);
                pedido.getResponseBody().write(corpo);
            }
        });
        servidor.createContext("/auth/sign_out", pedido -> {
            try (pedido) {
                encerrou.set("DELETE".equals(pedido.getRequestMethod())
                        && "sessao-ficticia".equals(pedido.getRequestHeaders().getFirst("access-token")));
                pedido.sendResponseHeaders(200, -1);
            }
        });
        servidor.start();
        try {
            var contas = new ContasServicosInstalacao("", "", "http://127.0.0.1:" + servidor.getAddress().getPort(),
                    "", "", "", new ObjectMapper());
            var acesso = contas.autenticarChatwoot("ana@example.test", "senha-ficticia");
            assertEquals(7, acesso.usuario());
            assertEquals(java.util.List.of(1L, 2L),
                    acesso.organizacoes().stream().map(ContasServicosInstalacao.OrganizacaoChatwoot::id).toList());
            assertTrue(encerrou.get());

            administrador.set(false);
            var erro = assertThrows(ResponseStatusException.class,
                    () -> contas.autenticarChatwoot("ana@example.test", "senha-ficticia"));
            assertEquals(403, erro.getStatusCode().value());
        } finally {
            servidor.stop(0);
        }
    }

}
