package com.afirma.assina;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
class ReinicioChatwootInstalacao {
    private static final Path ARQUIVO_CHAVE = Path.of("/reinicio-chatwoot/chave");
    private final HttpClient cliente = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final String endereco;

    ReinicioChatwootInstalacao(@Value("${APP_INSTALACAO_CHATWOOT_REINICIO:}") String endereco) {
        this.endereco = endereco;
    }

    boolean disponivel() {
        return "http://chatwoot-reiniciar:3010/reiniciar".equals(endereco) && Files.isReadable(ARQUIVO_CHAVE);
    }

    void executar() {
        if (!disponivel()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "O reinício do Chatwoot está indisponível nesta instalação.");
        }
        try {
            String chave = Files.readString(ARQUIVO_CHAVE);
            var pedido = HttpRequest.newBuilder(URI.create(endereco)).timeout(Duration.ofSeconds(40))
                    .header("X-Afirma-Reinicio", chave).POST(HttpRequest.BodyPublishers.noBody()).build();
            if (cliente.send(pedido, HttpResponse.BodyHandlers.discarding()).statusCode() == 204) return;
        } catch (InterruptedException erro) {
            Thread.currentThread().interrupt();
        } catch (IOException erro) {
            // Uma nova tentativa pode continuar uma limpeza interrompida.
        }
        throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                "A limpeza do Chatwoot não foi confirmada. Tente novamente.");
    }
}
