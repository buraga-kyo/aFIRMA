package com.afirma.assina;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class ValidadorRegraBpmnTest {
  private final String referencia = new ClassPathResource("static/js/processos/assinatura-referencia.bpmn")
      .getContentAsString(StandardCharsets.UTF_8);

  ValidadorRegraBpmnTest() throws java.io.IOException {}

  @Test
  void referenciaPodeSerPublicada() {
    assertDoesNotThrow(() -> ValidadorRegraBpmn.validar(referencia, true));
  }

  @Test
  void tarefaSemVinculoPodeFicarEmRascunho() {
    String rascunho = referencia.replace("id=\"preparar\"", "id=\"tarefa_nova\"");
    assertDoesNotThrow(() -> ValidadorRegraBpmn.validar(rascunho, false));
    var erro = assertThrows(ResponseStatusException.class, () -> ValidadorRegraBpmn.validar(rascunho, true));
    assertEquals(HttpStatus.BAD_REQUEST, erro.getStatusCode());
    assertTrue(erro.getReason().contains("tarefa_nova"));
  }

  @Test
  void impedeFluxoComDestinoInexistente() {
    String invalido = referencia.replace("targetRef=\"fim\"", "targetRef=\"desconhecido\"");
    var erro = assertThrows(ResponseStatusException.class, () -> ValidadorRegraBpmn.validar(invalido, true));
    assertTrue(erro.getReason().contains("origem ou destino"));
  }

  @Test
  void rejeitaDeclaracoesDeEntidadeNoRascunho() {
    String invalido = referencia.replace("?>", "?>\n<!DOCTYPE definicoes [<!ENTITY dado 'texto'>]>");
    assertThrows(ResponseStatusException.class, () -> ValidadorRegraBpmn.validar(invalido, false));
  }
}
