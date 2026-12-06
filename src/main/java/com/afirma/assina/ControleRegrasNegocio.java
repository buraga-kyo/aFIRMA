package com.afirma.assina;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/regras-negocio")
public class ControleRegrasNegocio {
  private final IdentidadeAssineai identidade;
  private final RegrasNegocio regras;

  public ControleRegrasNegocio(IdentidadeAssineai identidade, RegrasNegocio regras) {
    this.identidade = identidade;
    this.regras = regras;
  }

  @GetMapping
  public List<RegrasNegocio.Resumo> listar(HttpServletRequest pedido) {
    return regras.listar(empresa(identidade.autenticar(pedido)));
  }

  @PostMapping
  public RegrasNegocio.Rascunho criar(HttpServletRequest pedido, @RequestBody NovaRegra entrada) {
    return regras.criar(empresa(identidade.autenticar(pedido)), entrada.nome());
  }

  @GetMapping("/{id}")
  public RegrasNegocio.Rascunho obter(HttpServletRequest pedido, @PathVariable UUID id) {
    return regras.obter(empresa(identidade.autenticar(pedido)), id);
  }

  @PutMapping("/{id}")
  public RegrasNegocio.Rascunho salvar(HttpServletRequest pedido, @PathVariable UUID id, @RequestBody Edicao entrada) {
    return regras.salvar(empresa(identidade.autenticar(pedido)), id, entrada.revisao(), entrada.bpmn());
  }

  @PostMapping("/{id}/publicar")
  public RegrasNegocio.Publicacao publicar(HttpServletRequest pedido, @PathVariable UUID id, @RequestBody Edicao entrada) {
    String ator = identidade.autenticar(pedido);
    return regras.publicar(empresa(ator), id, entrada.revisao(), ator);
  }

  private long empresa(String ator) {
    return BancoAssineai.id(identidade.empresa(ator), "EmpresaId");
  }

  public record NovaRegra(String nome) {}
  public record Edicao(long revisao, String bpmn) {}
}
