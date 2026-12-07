package com.afirma.assina;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import java.util.Map;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;

class NavegacaoTratorTest {
  @Test void inventorEConexoesSaoConteudoDoTratorComNavegacaoOriginal() throws Exception {
    var resolver=new ClassLoaderTemplateResolver();resolver.setPrefix("templates/");resolver.setSuffix(".html");resolver.setTemplateMode("HTML");
    var motor=new SpringTemplateEngine();motor.setTemplateResolver(resolver);
    var pasta=Path.of("target/telas-trator-test");Files.createDirectories(pasta);
    for (var tela:Map.of("inventor","inventor","inventor-configuracao","conexoes","documentos-assinatura","documentos","modelos-email-assinatura","emails").entrySet()) {
      var contexto=contexto();contexto.setVariable("telaTrator",tela.getValue());
      if (tela.getValue().equals("emails")) {
        contexto.setVariable("variaveisEmail", VariaveisEmailAssinatura.catalogo());
        contexto.setVariable("momentosEmail", MomentoEmailAssinatura.values());
      }
      String html=motor.process("paginas/assinaturas/documentos-assinatura",contexto);
      assertTrue(html.contains("id=\"tabela-montagem\""));
      assertTrue(html.contains("id=\"lista-token\""));
      assertTrue(html.contains("href=\"/chat\""));assertTrue(html.contains("href=\"/advai\""));
      assertFalse(html.contains("trator-assineai-menu"));
      assertEquals(tela.getValue().equals("emails"), html.contains("<iframe"));
      assertTrue(html.contains("href=\"/assineai/modelos-email\""));
      if (tela.getValue().equals("emails")) {
        assertTrue(html.contains("id=\"modelos-email\" hidden"));
        assertTrue(html.contains("id=\"cartas-novo\""));
        assertTrue(html.indexOf("id=\"email-modelo-modo\"") < html.indexOf("id=\"email-modelo-momento\""));
        assertTrue(html.indexOf("id=\"email-modelo-maily\"") < html.indexOf("id=\"email-modelo-painel-previa\""));
        assertTrue(html.contains("id=\"alternar-largura\""));
        for (var momento : MomentoEmailAssinatura.values())
          assertTrue(html.contains("value=\"" + momento.id() + "\""), momento.id());
        for (var variavel : VariaveisEmailAssinatura.catalogo())
          assertTrue(html.contains("value=\"" + variavel.nome() + "\""), variavel.nome());
        assertTrue(html.indexOf("href=\"/advai\"") < html.indexOf("href=\"/assineai/modelos-email\""));
        assertFalse(html.contains("src=\"/js/documentos-assinatura.js\""));
        assertTrue(html.contains("aria-current=\"page\">Cartas"));
      }
      if(tela.getValue().equals("inventor") || tela.getValue().equals("conexoes")) {
        assertTrue(html.contains("id=\"painel-inventor-trator\""));
        switch (tela.getValue()) {
          case "inventor" -> assertTrue(html.contains("id=\"nostr-pdf\""));
          case "conexoes" -> assertTrue(html.contains("id=\"conexao-nostr\""));
          default -> fail("Tela desconhecida");
        }
      } else assertFalse(html.contains("id=\"painel-inventor-trator\""));
      Files.writeString(pasta.resolve(tela.getKey()+".html"),html);
    }
  }

  @Test void regrasDeNegocioCompoeModeloEditorEAcesso() throws Exception {
    var resolver = new ClassLoaderTemplateResolver();
    resolver.setPrefix("templates/");
    resolver.setSuffix(".html");
    resolver.setTemplateMode("HTML");
    var motor = new SpringTemplateEngine();
    motor.setTemplateResolver(resolver);
    String html = motor.process(new ControlePaginaAssinatura().regrasNegocio(), contexto());
    assertTrue(html.contains("id=\"regras-negocio\""));
    assertTrue(html.contains("id=\"regras-tabela\""));
    assertEquals(1, html.split("id=\"regra-editor\"", -1).length - 1);
    assertEquals(1, html.split("id=\"lista-token\"", -1).length - 1);
    assertFalse(html.contains("id=\"fonte-assinaturas\""));
    var pasta = Path.of("target/telas-trator-test");
    Files.createDirectories(pasta);
    Files.writeString(pasta.resolve("regras-negocio.html"), html);
  }

  @Test void paginasOrganizadasPorModuloContinuamRenderizando() throws Exception {
    var resolver = new ClassLoaderTemplateResolver();
    resolver.setPrefix("templates/");
    resolver.setSuffix(".html");
    resolver.setTemplateMode("HTML");
    var motor = new SpringTemplateEngine();
    motor.setTemplateResolver(resolver);
    var contexto = contexto();
    contexto.setVariable("menuFirma", List.of());
    contexto.setVariable("moduloFirma", "contatos");
    contexto.setVariable("incorporado", false);
    contexto.setVariable("urlChat", "/chat");
    var raiz = Path.of("src/main/resources/templates");
    try (var caminhos = Files.walk(raiz.resolve("paginas"))) {
      for (Path arquivo : caminhos.filter(pasta -> pasta.toString().endsWith(".html")).toList()) {
        String pagina = raiz.relativize(arquivo).toString().replace('\\', '/').replaceFirst("\\.html$", "");
        String html = assertDoesNotThrow(() -> motor.process(pagina, contexto), pagina);
        assertTrue(html.contains("<body"), pagina);
        assertFalse(html.contains("th:replace="), pagina);
      }
    }
  }

  private WebContext contexto() {
    var pedido = new MockHttpServletRequest();
    var aplicacao = JakartaServletWebApplication.buildApplication(pedido.getServletContext());
    return new WebContext(aplicacao.buildExchange(pedido, new MockHttpServletResponse()));
  }
}
