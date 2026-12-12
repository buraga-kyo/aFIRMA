package com.afirma.assina;

import java.io.BufferedReader;
import java.io.IOException;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.channels.Channels;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
class ReinicioAmbienteInstalacao {
    private final String caminho;

    ReinicioAmbienteInstalacao(@Value("${APP_INSTALACAO_CANAL_REINICIO:}") String caminho) {
        this.caminho = caminho;
    }

    boolean disponivel() {
        if (caminho.isBlank()) return false;
        try {
            consultar("ESTADO");
            return true;
        } catch (ResponseStatusException erro) {
            return false;
        }
    }

    String consultar(String comando) {
        if (!caminho.isBlank()) {
            try (var canal = SocketChannel.open(StandardProtocolFamily.UNIX)) {
                canal.connect(UnixDomainSocketAddress.of(Path.of(caminho)));
                var pedido = StandardCharsets.US_ASCII.encode(comando + "\n");
                while (pedido.hasRemaining()) canal.write(pedido);
                try (var resposta = new BufferedReader(Channels.newReader(canal, StandardCharsets.US_ASCII))) {
                    var estado = resposta.readLine();
                    if (estado != null) return estado;
                }
            } catch (IOException erro) {
                // O controle local pode estar parado ou ter sido reiniciado.
            }
        }
        throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "O controle de limpeza do ambiente local está indisponível.");
    }
}
