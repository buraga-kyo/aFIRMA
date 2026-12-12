package com.afirma.assina;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.Instant;
import java.util.Set;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.web.webauthn.api.Bytes;
import org.springframework.security.web.webauthn.api.ImmutableCredentialRecord;
import org.springframework.security.web.webauthn.api.ImmutablePublicKeyCose;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialType;
import org.springframework.security.web.webauthn.api.ImmutablePublicKeyCredentialUserEntity;
import org.springframework.security.web.webauthn.management.JdbcPublicKeyCredentialUserEntityRepository;
import org.springframework.security.web.webauthn.management.JdbcUserCredentialRepository;

@EnabledIfEnvironmentVariable(named = "AFIRMA_GLOBAL_TEST_URL", matches = ".+")
class InstalacaoGlobalBancoTest {
    @Test
    void persisteERevogaPasskeyDentroDoUsuario() {
        var origem = new DriverManagerDataSource(System.getenv("AFIRMA_GLOBAL_TEST_URL"),
                "postgres", "senha-isolada-testes");
        var estrutura = new ResourceDatabasePopulator(new ClassPathResource("db/estrutura-global.sql"));
        estrutura.setSeparator("@@");
        estrutura.execute(origem);
        estrutura.execute(origem);
        var banco = new JdbcTemplate(origem);
        int usuario = banco.queryForObject("""
            INSERT INTO "GLOBAL" ("GlobalNomeUsuario", "GlobalSobrenomeUsuario", "GlobalEmailUsuario")
            VALUES ('Ana', 'Teste', 'regressao-global@example.test') RETURNING "GlobalId"
            """, Integer.class);
        var entidades = new JdbcPublicKeyCredentialUserEntityRepository(banco);
        var credenciais = new JdbcUserCredentialRepository(banco);
        var titular = Bytes.fromBase64("YW5hLXRlc3Rl");
        var id = Bytes.fromBase64("Y3JlZGVuY2lhbA");
        byte[] chave = {1, 2, 3};
        try {
            entidades.save(ImmutablePublicKeyCredentialUserEntity.builder().id(titular)
                    .name("firma:" + usuario).displayName("Ana Teste").build());
            var credencial = ImmutableCredentialRecord.builder().credentialId(id).userEntityUserId(titular)
                    .credentialType(PublicKeyCredentialType.PUBLIC_KEY).publicKey(new ImmutablePublicKeyCose(chave))
                    .transports(Set.of()).created(Instant.now()).label("Credencial de teste").build();
            credenciais.save(credencial);
            assertArrayEquals(chave, credenciais.findByCredentialId(id).getPublicKey().getBytes());
            assertEquals(id, credenciais.findByUserId(titular).getFirst().getCredentialId());
            credenciais.save(ImmutableCredentialRecord.fromCredentialRecord(credencial).signatureCount(3).build());
            assertEquals(3, credenciais.findByCredentialId(id).getSignatureCount());
            credenciais.delete(id);
            assertNull(credenciais.findByCredentialId(id));
            assertFalse(Boolean.TRUE.equals(banco.queryForObject("""
                SELECT jsonb_exists("GlobalPasskeysUsuario", ?) FROM "GLOBAL" WHERE "GlobalId"=?
                """, Boolean.class, id.toBase64UrlString(), usuario)));
        } finally {
            banco.update("""
                DELETE FROM "GLOBAL" WHERE "GlobalId"=?
                """, usuario);
        }
    }
}
