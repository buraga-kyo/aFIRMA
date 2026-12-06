package com.afirma.assina;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class ControlePaginaAssinatura {

  @GetMapping({ "/", "/institucional" })
  public String inicio() {
    return "inicio";
  }

  @GetMapping("/assineai/pagina-assinatura")
  public String paginaAssinatura() {
    return "pagina-assinatura";
  }

  @GetMapping("/assineai/inventor")
  public String inventor(Model modeloPagina) {
    modeloPagina.addAttribute("telaTrator", "inventor");
    return "documentos-assinatura";
  }

  @GetMapping("/assineai/inventor/configuracao")
  public String configurarInventor(Model modeloPagina) { modeloPagina.addAttribute("telaTrator", "conexoes"); return "documentos-assinatura"; }

  @GetMapping("/assineai/modelos-email")
  public String modelosEmail(Model modeloPagina) {
    modeloPagina.addAttribute("telaTrator", "emails");
    modeloPagina.addAttribute("variaveisEmail", VariaveisEmailAssinatura.catalogo());
    modeloPagina.addAttribute("momentosEmail", MomentoEmailAssinatura.values());
    return "documentos-assinatura";
  }

  @GetMapping("/assinatura")
  public String assinatura() {
    return "assinatura";
  }

  @GetMapping("/afirma/regras-de-negocio")
  public String regrasNegocio() { return "regras-negocio"; }

  @GetMapping({"/afirma/trator", "/assineai/trator", "/assinatura/documentos"})
  public String documentos(Model modeloPagina) {
    return "documentos-assinatura";
  }

  @GetMapping("/preparar-assinaturas")
  public String prepararAssinaturas() {
    return "preparar-assinaturas";
  }

  @GetMapping({"/convite", "/convite/", "/convite/{token}"})
  public String convite() {
    return "convite";
  }

  @GetMapping({
    "/web-panels/assinar-documentos/{token}",
    "/web-panels/criar-assinatura/{token}",
  })
  public String conviteProducao() {
    return "convite-legado";
  }

  @GetMapping({"/web-panels/autenticidade-documento/{token}", "/web-panels/autenticidade-assinatura/{token}"})
  public String autenticidadeProducao() {
    return "autenticidade-assineai";
  }

  @GetMapping("/firma")
  public String empresa() {
    return "empresa-assineai";
  }

  @GetMapping("/empresa")
  public String empresaAntiga() {
    return "redirect:/firma";
  }

  @GetMapping("/advai")
  public String advai() {
    return "advai";
  }
}
