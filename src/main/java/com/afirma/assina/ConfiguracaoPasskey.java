package com.afirma.assina;

import java.net.URI;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.web.webauthn.api.AuthenticatorSelectionCriteria;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialRpEntity;
import org.springframework.security.web.webauthn.api.ResidentKeyRequirement;
import org.springframework.security.web.webauthn.api.UserVerificationRequirement;
import org.springframework.security.web.webauthn.management.JdbcPublicKeyCredentialUserEntityRepository;
import org.springframework.security.web.webauthn.management.JdbcUserCredentialRepository;
import org.springframework.security.web.webauthn.management.Webauthn4JRelyingPartyOperations;

@Configuration
class ConfiguracaoPasskey {
    @Bean
    OrigemPasskey origemPasskey(Environment ambiente,
            @Value("${APP_PASSKEY_ORIGEM:}") String configurada) {
        String origem = configurada.isBlank() && ambiente.matchesProfiles("local-test")
                ? "http://localhost:8081" : configurada;
        if (origem.isBlank()) return new OrigemPasskey("", "");
        URI endereco = URI.create(origem);
        String host = endereco.getHost();
        boolean protocoloValido = "https".equals(endereco.getScheme()) || ambiente.matchesProfiles("local-test")
                && "http".equals(endereco.getScheme()) && "localhost".equals(host);
        if (!protocoloValido || host == null || endereco.getRawUserInfo() != null
                || !origem.equals(endereco.getScheme() + "://" + endereco.getRawAuthority())) {
            throw new IllegalArgumentException("APP_PASSKEY_ORIGEM deve conter a origem HTTPS sem caminho");
        }
        return new OrigemPasskey(origem, host);
    }

    @Bean
    Webauthn4JRelyingPartyOperations operacoesPasskey(JdbcTemplate banco, OrigemPasskey origem) {
        var rp = PublicKeyCredentialRpEntity.builder().id(origem.rpId().isEmpty() ? "localhost" : origem.rpId())
                .name("aFIRMA").build();
        var operacoes = new Webauthn4JRelyingPartyOperations(
                new JdbcPublicKeyCredentialUserEntityRepository(banco), new JdbcUserCredentialRepository(banco),
                rp, Set.of(origem.endereco()));
        operacoes.setCustomizeCreationOptions(opcoes -> opcoes.authenticatorSelection(
                AuthenticatorSelectionCriteria.builder().residentKey(ResidentKeyRequirement.REQUIRED)
                        .userVerification(UserVerificationRequirement.REQUIRED).build()));
        return operacoes;
    }

    record OrigemPasskey(String endereco, String rpId) {
        boolean aceita(String origem) {
            return !endereco.isEmpty() && endereco.equals(origem);
        }
    }
}
