package com.afirma.assina;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.Base64;
import org.springframework.jdbc.core.JdbcTemplate;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Escolhe o caminho do envio: ServicoCanalOficial para Meta ou a ponte para o WhatsApp conectado por QR. */
@Component
public class ChatTransporte {
  private final HttpClient cliente =
      HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
  private final ObjectMapper json;
  private final URI base;
  private final String chave;
  private final JdbcTemplate banco;
  private final ServicoCanalOficial oficial;

  public ChatTransporte(
      ObjectMapper json,
      JdbcTemplate banco,
      ServicoCanalOficial oficial,
      @Value("${APP_CHAT_BRIDGE_URL:http://127.0.0.1:8091}") String endereco,
      @Value("${APP_CHAT_BRIDGE_KEY:}") String chave) {
    this.json = json;
    this.base = URI.create(endereco);
    this.chave = chave;
    this.banco = banco;
    this.oficial = oficial;
  }

  private JsonNode chamar(String metodo, String caminho, Object corpo) {
    if (chave.length() < 32)
      throw new ResponseStatusException(
          HttpStatus.SERVICE_UNAVAILABLE, "Ponte WhatsApp sem chave configurada");
    try {
      HttpRequest.Builder pedido =
          HttpRequest.newBuilder(base.resolve(caminho))
              .timeout(Duration.ofSeconds(caminho.endsWith("/arquivos") ? 60 : 15))
              .header("X-Chat-Bridge-Key", chave);
      if (corpo == null) pedido.method(metodo, HttpRequest.BodyPublishers.noBody());
      else
        pedido
            .header("Content-Type", "application/json")
            .method(metodo, HttpRequest.BodyPublishers.ofString(json.writeValueAsString(corpo)));
      HttpResponse<String> resposta =
          cliente.send(pedido.build(), HttpResponse.BodyHandlers.ofString());
      if (resposta.statusCode() < 200 || resposta.statusCode() >= 300)
        throw new ResponseStatusException(
            HttpStatus.BAD_GATEWAY, "Ponte WhatsApp recusou a operação");
      return resposta.body().isBlank() ? json.createObjectNode() : json.readTree(resposta.body());
    } catch (ResponseStatusException erro) {
      throw erro;
    } catch (Exception erro) {
      if (erro instanceof InterruptedException) Thread.currentThread().interrupt();
      if (metodo.equals("POST")
          && (caminho.endsWith("/mensagens") || caminho.endsWith("/arquivos")))
        throw new EntregaIndeterminada();
      throw new ResponseStatusException(
          HttpStatus.BAD_GATEWAY, "Ponte WhatsApp indisponível", erro);
    }
  }

  public void conectar(UUID canal) {
    chamar("POST", "/sessoes/" + canal, null);
  }

  public JsonNode conexao(UUID canal) {
    return chamar("GET", "/sessoes/" + canal + "/conexao", null);
  }

  public JsonNode historico(UUID canal, boolean iniciar) {
    return chamar(iniciar ? "POST" : "GET", "/sessoes/" + canal + "/historico", null);
  }

  public String fotoContato(UUID canal, String telefone) {
    var foto =
        chamar("POST", "/sessoes/" + canal + "/foto", Map.of("telefone", telefone)).path("foto");
    return foto.isNull() || foto.isMissingNode() ? null : foto.asText();
  }

  public boolean configurado() {
    return chave.length() >= 32;
  }

  public void desconectar(UUID canal) {
    chamar("DELETE", "/sessoes/" + canal, null);
  }

  public String qr(UUID canal) {
    String valor = chamar("GET", "/sessoes/" + canal + "/qr", null).path("qr").asText();
    if (valor.isBlank())
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "QR ainda indisponível");
    return valor;
  }

  public String estado(UUID canal) {
    return chamar("GET", "/sessoes/" + canal + "/estado", null).path("estado").asText();
  }

  public String enviar(UUID canal, String telefone, String texto) {
    return enviar(canal, telefone, texto, null);
  }

  public String enviar(UUID canal, String telefone, String texto, String resposta) {
    String provedor =
        banco.queryForObject("SELECT provedor FROM chat_canal WHERE id = ?", String.class, canal);
    if ("META".equals(provedor)) return oficial.enviar(canal, telefone, texto, resposta);
    return enviarBaileys(canal, telefone, texto, resposta);
  }

  String enviarBaileys(UUID canal, String telefone, String texto, String resposta) {
    String identificador =
        chamar(
                "POST",
                "/sessoes/" + canal + "/mensagens",
                Map.of(
                    "telefone",
                    telefone,
                    "texto",
                    texto,
                    "resposta",
                    resposta == null ? "" : resposta))
            .path("identificador")
            .asText();
    if (identificador.isBlank())
      throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "WhatsApp não confirmou mensagem");
    return identificador;
  }

  public void mensagem(
      UUID canal, String telefone, String externo, boolean enviadaPorMim, String acao) {
    String provedor =
        banco.queryForObject("SELECT provedor FROM chat_canal WHERE id=?", String.class, canal);
    if ("META".equals(provedor)) {
      if (acao.equals("lida")) {
        oficial.marcarLida(canal, externo);
        return;
      }
      throw new ResponseStatusException(
          HttpStatus.UNPROCESSABLE_ENTITY,
          "A Meta não permite apagar mensagens enviadas por esta API");
    }
    chamar(
        "POST",
        "/sessoes/" + canal + "/" + acao,
        Map.of("telefone", telefone, "identificador", externo, "fromMe", enviadaPorMim));
  }

  public String enviarArquivo(
      UUID canal, String telefone, String nome, String tipoMime, byte[] conteudo, String legenda) {
    String provedor =
        banco.queryForObject("SELECT provedor FROM chat_canal WHERE id = ?", String.class, canal);
    if ("META".equals(provedor))
      return oficial.enviarArquivo(canal, telefone, nome, tipoMime, conteudo, legenda);
    Map<String, String> corpo = new java.util.HashMap<>();
    corpo.put("telefone", telefone);
    corpo.put("nome", nome);
    corpo.put("tipoMime", tipoMime);
    corpo.put("conteudo", Base64.getEncoder().encodeToString(conteudo));
    if (legenda != null) corpo.put("legenda", legenda);
    String identificador =
        chamar("POST", "/sessoes/" + canal + "/arquivos", corpo).path("identificador").asText();
    if (identificador.isBlank())
      throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Canal não confirmou o arquivo");
    return identificador;
  }
}
