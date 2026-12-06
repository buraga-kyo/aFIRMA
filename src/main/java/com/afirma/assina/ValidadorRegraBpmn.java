package com.afirma.assina;

import java.io.StringReader;
import java.util.HashSet;
import java.util.Set;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

final class ValidadorRegraBpmn {
  private static final String BPMN = "http://www.omg.org/spec/BPMN/20100524/MODEL";
  private static final String DIAGRAMA = "http://www.omg.org/spec/BPMN/20100524/DI";
  private static final Set<String> TIPOS = Set.of("startEvent", "endEvent", "userTask", "serviceTask",
    "exclusiveGateway", "parallelGateway", "sequenceFlow", "documentation");
  static final Set<String> VINCULOS = Set.of("preparar", "notificar", "assinar", "finalizar", "recusado", "cancelado", "fim", "inicio");

  private ValidadorRegraBpmn() {}

  static void validar(String xml, boolean publicar) {
    if (xml == null || xml.isBlank() || xml.length() > 250_000) {
      throw invalido("Informe um BPMN de até 250 mil caracteres.");
    }
    try {
      var fabrica = DocumentBuilderFactory.newInstance();
      fabrica.setNamespaceAware(true);
      fabrica.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
      fabrica.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
      fabrica.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
      fabrica.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
      var documento = fabrica.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
      var raiz = documento.getDocumentElement();
      var processos = raiz.getElementsByTagNameNS(BPMN, "process");
      if (!BPMN.equals(raiz.getNamespaceURI()) || !"definitions".equals(raiz.getLocalName())
          || processos.getLength() != 1 || raiz.getElementsByTagNameNS(DIAGRAMA, "BPMNPlane").getLength() != 1) {
        throw invalido("O diagrama precisa conter um processo BPMN e seu plano visual.");
      }
      if (publicar) validarPublicacao((Element) processos.item(0));
    } catch (ParserConfigurationException erro) {
      throw new IllegalStateException("Não foi possível configurar o leitor de BPMN.", erro);
    } catch (SAXException | java.io.IOException erro) {
      throw invalido("O XML do diagrama BPMN é inválido.");
    }
  }

  private static void validarPublicacao(Element processo) {
    Set<String> etapas = new HashSet<>();
    boolean inicio = false;
    boolean fim = false;
    for (var filho = processo.getFirstChild(); filho != null; filho = filho.getNextSibling()) {
      if (!(filho instanceof Element elemento)) continue;
      String tipo = elemento.getLocalName();
      if (!BPMN.equals(elemento.getNamespaceURI()) || tipo == null || !TIPOS.contains(tipo)) {
        throw invalido("Elemento BPMN não disponível para publicação: " + elemento.getNodeName());
      }
      String id = elemento.getAttribute("id");
      if (tipo.endsWith("Task") && !VINCULOS.contains(id)) {
        throw invalido("Etapa sem vínculo conhecido: " + id);
      }
      if (!tipo.equals("sequenceFlow") && !tipo.equals("documentation") && (id.isBlank() || !etapas.add(id))) {
        throw invalido("Informe identificadores únicos para as etapas.");
      }
      inicio |= tipo.equals("startEvent");
      fim |= tipo.equals("endEvent");
    }
    if (!inicio || !fim) throw invalido("Inclua pelo menos um início e um fim.");
    var fluxos = processo.getElementsByTagNameNS(BPMN, "sequenceFlow");
    for (int indice = 0; indice < fluxos.getLength(); indice++) {
      var fluxo = (Element) fluxos.item(indice);
      if (!etapas.contains(fluxo.getAttribute("sourceRef")) || !etapas.contains(fluxo.getAttribute("targetRef"))) {
        throw invalido("O fluxo tem uma ligação sem origem ou destino válido.");
      }
    }
  }

  private static ResponseStatusException invalido(String mensagem) {
    return new ResponseStatusException(HttpStatus.BAD_REQUEST, mensagem);
  }
}
