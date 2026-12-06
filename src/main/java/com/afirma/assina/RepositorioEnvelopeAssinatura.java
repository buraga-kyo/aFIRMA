package com.afirma.assina;

import java.util.Optional;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RepositorioEnvelopeAssinatura extends JpaRepository<EnvelopeAssinatura, UUID> {
    @Query(value = """
        SELECT p.id
        FROM regra_negocio r JOIN regra_negocio_publicacao p ON p.regra_id = r.id
        WHERE r.chave = 'assinatura' AND r.empresa_id IN (
          SELECT empresa_id FROM firma_assineai_identidade WHERE identidade = :criador
        )
        ORDER BY p.publicado_em DESC, p.versao DESC LIMIT 1
        """, nativeQuery = true)
    UUID publicacaoAtual(@Param("criador") String criador);

    @Query(value = """
        SELECT p.id
        FROM regra_negocio r JOIN regra_negocio_publicacao p ON p.regra_id = r.id
        WHERE r.chave = 'assinatura' AND r.empresa_id IN (
          SELECT v.empresa_id FROM firma_relacionamento_empresa v
          JOIN firma_identidade."Usuario" u ON u."UsuarioClienteId" = v.cliente_id
            AND u."RepositorioId" = v.repositorio_id
          WHERE concat('firma:', u.id) = :criador
        )
        ORDER BY p.publicado_em DESC, p.versao DESC LIMIT 1
        """, nativeQuery = true)
    UUID publicacaoAtualUsuario(@Param("criador") String criador);

    @Query(value = """
        SELECT p.bpmn FROM envelope_assinatura e
        JOIN regra_negocio_publicacao p ON p.id = e.regra_publicacao_id
        WHERE e.id = :id AND e.criador = :criador AND e.excluido_em IS NULL
        """, nativeQuery = true)
    Optional<String> bpmnPublicado(@Param("id") UUID id, @Param("criador") String criador);

	interface ResumoEnvelope {
		UUID getId();
		String getNomeDocumento();
        String getNomeEmpresa();
        Boolean getEmpresaParticipante();
        java.time.Instant getEmpresaAssinouEm();
		java.time.Instant getCriadoEm();
		String getCriador();
        String getStatus();
		java.time.Instant getFinalizadoEm();
	}

    @Query(value = """
        SELECT id, nome_documento AS "nomeDocumento", nome_empresa AS "nomeEmpresa", criado_em AS "criadoEm",
               criador, status, finalizado_em AS "finalizadoEm", empresa_assinou_em AS "empresaAssinouEm",
               COALESCE(CAST(CAST(configuracao_registro_assinatura AS jsonb)->>'empresaParticipante' AS boolean), TRUE) AS "empresaParticipante"
        FROM envelope_assinatura WHERE criador=:criador AND excluido_em IS NULL ORDER BY criado_em DESC
        """, nativeQuery = true)
    List<ResumoEnvelope> findResumoByCriadorAndExcluidoEmIsNullOrderByCriadoEmDesc(@Param("criador") String criador);
	
	List<EnvelopeAssinatura> findByCriadorAndExcluidoEmIsNullOrderByCriadoEmDesc(String criador);
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select envelope from EnvelopeAssinatura envelope where envelope.id = :id")
	Optional<EnvelopeAssinatura> buscarParaFinalizar(@Param("id") UUID id);
}
