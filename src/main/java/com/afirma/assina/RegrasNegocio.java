package com.afirma.assina;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class RegrasNegocio {
  private static final String RESUMO_MODELO_ANTERIOR = "faa6e25bb62ea112be86e6ef5fb9e8cc";
  private static final String CAMPOS = """
    SELECT r.id, r.nome, r.chave, r.revisao, publicado.versao, publicado.publicado_em, publicado.publicado_por
    FROM regra_negocio r
    LEFT JOIN LATERAL (
      SELECT versao, publicado_em, publicado_por FROM regra_negocio_publicacao
      WHERE regra_id = r.id ORDER BY versao DESC LIMIT 1
    ) publicado ON true
    """;

  private final JdbcTemplate banco;
  private final String referencia;

  public RegrasNegocio(JdbcTemplate banco) throws IOException {
    this.banco = banco;
    this.referencia = new ClassPathResource("static/js/processos/assinatura-referencia.bpmn")
        .getContentAsString(StandardCharsets.UTF_8);
  }

  @Transactional
  public List<Resumo> listar(long empresa) {
    banco.update("""
      INSERT INTO regra_negocio (id, empresa_id, chave, nome, rascunho)
      VALUES (?, ?, 'assinatura', '+ Assinatura', ?) ON CONFLICT (empresa_id, chave) DO NOTHING
      """, UUID.randomUUID(), empresa, referencia);
    var modelosAntigos = banco.queryForList("""
      SELECT id FROM regra_negocio
      WHERE empresa_id = ? AND chave = 'assinatura' AND revisao = 1 AND md5(rascunho) = ?
      FOR UPDATE
      """, UUID.class, empresa, RESUMO_MODELO_ANTERIOR);
    for (UUID id : modelosAntigos) {
      banco.update("""
        UPDATE regra_negocio SET rascunho = ?, revisao = revisao + 1
        WHERE id = ? AND NOT EXISTS (SELECT 1 FROM regra_negocio_publicacao WHERE regra_id = ?)
        """, referencia, id, id);
    }
    return banco.query(CAMPOS + " WHERE r.empresa_id = ? ORDER BY r.nome, r.id",
        (linha, indice) -> new Resumo(linha.getObject("id", UUID.class), linha.getString("nome"),
            linha.getString("chave"), linha.getLong("revisao"), linha.getObject("versao", Long.class),
            linha.getObject("publicado_em", OffsetDateTime.class), linha.getString("publicado_por")), empresa);
  }

  public Rascunho obter(long empresa, UUID id) {
    return banco.query("""
      SELECT id, nome, chave, rascunho, revisao FROM regra_negocio WHERE empresa_id = ? AND id = ?
      """, (linha, indice) -> new Rascunho(linha.getObject("id", UUID.class), linha.getString("nome"),
        linha.getString("chave"), linha.getString("rascunho"), linha.getLong("revisao")), empresa, id)
        .stream().findFirst().orElseThrow(RegrasNegocio::naoEncontrada);
  }

  @Transactional
  public Rascunho criar(long empresa, String nome) {
    if (nome == null || nome.isBlank() || nome.strip().length() > 120) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe um nome de até 120 caracteres.");
    }
    UUID id = UUID.randomUUID();
    banco.update("""
      INSERT INTO regra_negocio (id, empresa_id, chave, nome, rascunho) VALUES (?, ?, ?, ?, ?)
      """, id, empresa, id.toString(), nome.strip(), referencia);
    return obter(empresa, id);
  }

  @Transactional
  public Rascunho salvar(long empresa, UUID id, long revisao, String bpmn) {
    ValidadorRegraBpmn.validar(bpmn, false);
    if (banco.update("""
      UPDATE regra_negocio SET rascunho = ?, revisao = revisao + 1
      WHERE empresa_id = ? AND id = ? AND revisao = ?
      """, bpmn, empresa, id, revisao) == 0) {
      obter(empresa, id);
      throw conflito();
    }
    return obter(empresa, id);
  }

  @Transactional
  public Publicacao publicar(long empresa, UUID id, long revisao, String ator) {
    long atual = banco.query("""
      SELECT revisao FROM regra_negocio WHERE empresa_id = ? AND id = ? FOR UPDATE
      """, (linha, indice) -> linha.getLong(1), empresa, id)
        .stream().findFirst().orElseThrow(RegrasNegocio::naoEncontrada);
    if (atual != revisao) throw conflito();
    Rascunho regra = obter(empresa, id);
    ValidadorRegraBpmn.validar(regra.bpmn(), true);
    return banco.queryForObject("""
      INSERT INTO regra_negocio_publicacao (id, regra_id, versao, bpmn, publicado_por)
      SELECT ?, ?, COALESCE(MAX(versao), 0) + 1, ?, ? FROM regra_negocio_publicacao WHERE regra_id = ?
      RETURNING id, versao, publicado_em, publicado_por
      """, (linha, indice) -> new Publicacao(linha.getObject("id", UUID.class), linha.getLong("versao"),
          linha.getObject("publicado_em", OffsetDateTime.class), linha.getString("publicado_por")),
        UUID.randomUUID(), id, regra.bpmn(), ator, id);
  }

  private static ResponseStatusException naoEncontrada() {
    return new ResponseStatusException(HttpStatus.NOT_FOUND, "Regra de negócio não encontrada.");
  }

  private static ResponseStatusException conflito() {
    return new ResponseStatusException(HttpStatus.CONFLICT, "O rascunho mudou. Reabra a regra antes de salvar ou publicar.");
  }

  public record Resumo(UUID id, String nome, String chave, long revisao, Long versao, OffsetDateTime publicadoEm, String publicadoPor) {}
  public record Rascunho(UUID id, String nome, String chave, String bpmn, long revisao) {}
  public record Publicacao(UUID id, long versao, OffsetDateTime publicadoEm, String publicadoPor) {}
}
