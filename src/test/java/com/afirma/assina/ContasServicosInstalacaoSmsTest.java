package com.afirma.assina;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class ContasServicosInstalacaoSmsTest {
    @Test
    void confirmaSmsSomenteComCredenciaisValidasEAndroidVinculado() throws Exception {
        var dispositivos = new AtomicReference<>("[]");
        var servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/api/3rdparty/v1/devices", pedido -> {
            try (pedido) {
                boolean autorizado = "Basic YW5hOnRlc3Rl".equals(pedido.getRequestHeaders().getFirst("Authorization"));
                if (!autorizado) {
                    pedido.sendResponseHeaders(401, -1);
                    return;
                }
                byte[] corpo = dispositivos.get().getBytes(StandardCharsets.UTF_8);
                pedido.sendResponseHeaders(200, corpo.length);
                pedido.getResponseBody().write(corpo);
            }
        });
        servidor.start();
        try {
            String url = "http://127.0.0.1:" + servidor.getAddress().getPort() + "/api/3rdparty/v1/messages";
            var contas = new ContasServicosInstalacao("", "", "", "", "", url, new ObjectMapper());

            assertEquals("BLOQUEADO", contas.verificarSms("ana", "incorreta").estado());
            assertEquals("BLOQUEADO", contas.verificarSms("ana", "teste").estado());

            dispositivos.set("[{\"id\":\"android-teste\"}]");
            var resultado = contas.verificarSms("ana", "teste");
            assertEquals("PRONTO", resultado.estado());
            assertEquals("ana", resultado.identificador());
        } finally {
            servidor.stop(0);
        }
    }
}
