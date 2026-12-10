package com.afirma.assina;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
class IntegracaoMaily {
  private final String endereco;
  private final ObjectMapper json;
  private final HttpClient cliente = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();

  IntegracaoMaily(@Value("${APP_MAILY_URL_INTERNA:}") String endereco, ObjectMapper json) {
    this.endereco = endereco.replaceAll("/+$", "");
    this.json = json;
  }

  String renderizar(JsonNode documento, String htmlLocal) {
    if (endereco.isBlank() || documento == null || documento.isNull()) return htmlLocal;

    var dados = Map.of("content", documento.toString());
    var pedido = HttpRequest.newBuilder(URI.create(endereco + "/api/v1/emails/preview"))
        .timeout(Duration.ofSeconds(12))
        .header("Content-Type", "application/json")
        .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(dados)))
        .build();
    try {
      var resposta = cliente.send(pedido, HttpResponse.BodyHandlers.ofString());
      if (resposta.statusCode() != 200) throw indisponivel();
      var html = json.readTree(resposta.body()).path("html");
      if (!html.isTextual() || html.asText().isBlank()) throw indisponivel();
      return html.asText();
    } catch (InterruptedException erro) {
      Thread.currentThread().interrupt();
      throw indisponivel();
    } catch (IOException | tools.jackson.core.JacksonException erro) {
      throw indisponivel();
    }
  }

  private static ResponseStatusException indisponivel() {
    return new ResponseStatusException(HttpStatus.BAD_GATEWAY, "O Maily não conseguiu renderizar a prévia.");
  }
}
