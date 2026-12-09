package com.afirma.assina;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.server.ResponseStatusException;

class InventorPaginaTest {
  private MockHttpServletRequest pedido() {
    var pedido = new MockHttpServletRequest("GET", "/assineai/inventor");
    pedido.setServletPath("/assineai/inventor");
    return pedido;
  }

  @Test
  void abreBancadaPropria() {
    var modelo = new org.springframework.ui.ExtendedModelMap();
    assertEquals("paginas/assinaturas/documentos-assinatura", new ControlePaginaAssinatura().inventor(modelo));
    assertEquals("inventor", modelo.get("telaTrator"));
    assertEquals("paginas/assinaturas/documentos-assinatura", new ControlePaginaAssinatura().configurarInventor(modelo));
    assertEquals("conexoes", modelo.get("telaTrator"));
    assertEquals("paginas/assinaturas/assinatura", new ControlePaginaAssinatura().assinatura());
  }

  @Test
  void exigeSessaoPasskey() throws Exception {
    var acessos = mock(SessaoPasskey.class);
    var filtro = new FiltroPaginasPasskey(acessos);
    var pedido = pedido();
    var resposta = new MockHttpServletResponse();
    var cadeia = mock(FilterChain.class);
    when(acessos.buscar(pedido)).thenReturn(new SessaoPasskey.Acesso(1, java.time.Instant.now().plusSeconds(60)));
    filtro.doFilter(pedido, resposta, cadeia);
    verify(acessos).buscar(pedido);
    verify(cadeia).doFilter(pedido, resposta);
  }

  @Test
  void redirecionaQuandoNaoHaAcesso() throws Exception {
    var acessos = mock(SessaoPasskey.class);
    var resposta = new MockHttpServletResponse();
    var cadeia = mock(FilterChain.class);
    new FiltroPaginasPasskey(acessos).doFilter(pedido(), resposta, cadeia);
    assertEquals("/entrar", resposta.getRedirectedUrl());
    verifyNoInteractions(cadeia);
  }

  @Test
  void aplicaCabecalhosDePrivacidadeNaBancada() throws Exception {
    var resposta = new MockHttpServletResponse();
    new FiltroCabecalhosAssinatura().doFilter(pedido(), resposta, mock(FilterChain.class));
    assertEquals("no-store", resposta.getHeader("Cache-Control"));
    assertEquals("no-referrer", resposta.getHeader("Referrer-Policy"));
    assertTrue(resposta.getHeader("Content-Security-Policy").contains("script-src 'self'"));
  }

  @Test
  void ethereumContinuaDesativadoPorPadrao() {
    var servico = mock(ServicoAssinaturaBlockchain.class);
    var controle = new ControleAssinaturaBlockchain(servico, mock(PaginaAssinaturaEmpresa.class));
    var erro =
        assertThrows(
            ResponseStatusException.class,
            () ->
                controle.preparar(
                    new org.springframework.mock.web.MockMultipartFile("pdf", new byte[] {1}),
                    "carteira",
                    true,
                    "Firma",
                    null,
                    null,
                    pedido()));
    assertEquals(422, erro.getStatusCode().value());
    verifyNoInteractions(servico);
  }

  @Test
  void configuracaoExigeAcessoETemCabecalhosPrivados() throws Exception {
    var pedido = new MockHttpServletRequest("GET", "/assineai/inventor/configuracao");
    pedido.setServletPath("/assineai/inventor/configuracao");
    var acessos = mock(SessaoPasskey.class);
    var resposta = new MockHttpServletResponse();
    new FiltroPaginasPasskey(acessos).doFilter(pedido, resposta, mock(FilterChain.class));
    verify(acessos).buscar(pedido);
    new FiltroCabecalhosAssinatura().doFilter(pedido, resposta, mock(FilterChain.class));
    assertEquals("no-store", resposta.getHeader("Cache-Control"));
    assertEquals("DENY", resposta.getHeader("X-Frame-Options"));
  }
}
