package com.afirma.assina;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;

@Controller
public class ControlePaginaAssinatura {
  @Value("${APP_BPMN_URL_PUBLICA:}")
  private String bpmnUrl = "";

  @Value("${APP_MAILY_URL_PUBLICA:}")
  private String mailyUrl = "";

  @ModelAttribute
  public void enderecosEditores(Model modelo) {
    modelo.addAttribute("bpmnUrl", bpmnUrl);
    modelo.addAttribute("mailyUrl", mailyUrl);
  }


  @GetMapping({ "/", "/institucional" })
  public String inicio() {
    return "paginas/institucional/inicio";
  }

  @GetMapping("/assineai/pagina-assinatura")
  public String paginaAssinatura() {
    return "paginas/assinaturas/pagina-assinatura";
  }

  @GetMapping("/assineai/inventor")
  public String inventor(Model modeloPagina) {
    modeloPagina.addAttribute("telaTrator", "inventor");
    return "paginas/assinaturas/documentos-assinatura";
  }

  @GetMapping("/assineai/inventor/configuracao")
  public String configurarInventor(Model modeloPagina) { modeloPagina.addAttribute("telaTrator", "conexoes"); return "paginas/assinaturas/documentos-assinatura"; }

  @GetMapping("/assineai/modelos-email")
  public String modelosEmail(Model modeloPagina) {
    modeloPagina.addAttribute("telaTrator", "emails");
    modeloPagina.addAttribute("variaveisEmail", VariaveisEmailAssinatura.catalogo());
    modeloPagina.addAttribute("momentosEmail", MomentoEmailAssinatura.values());
    return "paginas/assinaturas/documentos-assinatura";
  }

  @GetMapping("/assinatura")
  public String assinatura() {
    return "paginas/assinaturas/assinatura";
  }

  @GetMapping("/afirma/regras-de-negocio")
  public String regrasNegocio() { return "paginas/regras-de-negocio/regras-negocio"; }

  @GetMapping({"/afirma/trator", "/assineai/trator", "/assinatura/documentos"})
  public String documentos(Model modeloPagina) {
    return "paginas/assinaturas/documentos-assinatura";
  }

  @GetMapping("/preparar-assinaturas")
  public String prepararAssinaturas() {
    return "paginas/assinaturas/preparar-assinaturas";
  }

  @GetMapping({"/convite", "/convite/", "/convite/{token}"})
  public String convite() {
    return "paginas/assinaturas/convite";
  }

  @GetMapping({
    "/web-panels/assinar-documentos/{token}",
    "/web-panels/criar-assinatura/{token}",
  })
  public String conviteProducao() {
    return "paginas/assinaturas/convite-legado";
  }

  @GetMapping({"/web-panels/autenticidade-documento/{token}", "/web-panels/autenticidade-assinatura/{token}"})
  public String autenticidadeProducao() {
    return "paginas/assinaturas/autenticidade-assineai";
  }

  @GetMapping("/firma")
  public String empresa() {
    return "paginas/assinaturas/empresa-assineai";
  }

  @GetMapping("/empresa")
  public String empresaAntiga() {
    return "redirect:/firma";
  }

  @GetMapping("/advai")
  public String advai() {
    return "paginas/propostas/advai";
  }
}
