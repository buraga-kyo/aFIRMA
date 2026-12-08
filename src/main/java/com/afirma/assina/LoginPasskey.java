package com.afirma.assina;

import java.time.Duration;
import java.util.List;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.web.webauthn.api.AuthenticatorAssertionResponse;
import org.springframework.security.web.webauthn.api.Bytes;
import org.springframework.security.web.webauthn.api.PublicKeyCredential;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialRequestOptions;
import org.springframework.security.web.webauthn.api.UserVerificationRequirement;
import org.springframework.security.web.webauthn.jackson.WebauthnJacksonModule;
import org.springframework.security.web.webauthn.management.ImmutablePublicKeyCredentialRequestOptionsRequest;
import org.springframework.security.web.webauthn.management.RelyingPartyAuthenticationRequest;
import org.springframework.security.web.webauthn.management.Webauthn4JRelyingPartyOperations;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Service
class LoginPasskey {
    static final String COOKIE_DESAFIO = "afirma_desafio_passkey";
    private final JdbcTemplate banco;
    private final Webauthn4JRelyingPartyOperations operacoes;
    private final SessaoPasskey sessoes;
    private final TransactionTemplate transacao;
    private final ConfiguracaoPasskey.OrigemPasskey origem;
    private final JsonMapper json = JsonMapper.builder().addModule(new WebauthnJacksonModule()).build();

    LoginPasskey(JdbcTemplate banco, Webauthn4JRelyingPartyOperations operacoes,
            SessaoPasskey sessoes, TransactionTemplate transacao, ConfiguracaoPasskey.OrigemPasskey origem) {
        this.banco = banco;
        this.operacoes = operacoes;
        this.sessoes = sessoes;
        this.transacao = transacao;
        this.origem = origem;
    }

    Opcao iniciar(HttpServletRequest pedido) {
        String anterior = SessaoPasskey.lerCookie(pedido, COOKIE_DESAFIO);
        banco.update("DELETE FROM passkey_desafio_login WHERE expira_em<=now() OR resumo=?",
                anterior == null ? "" : SegredosAssinatura.resumo(anterior));
        var padrao = operacoes.createCredentialRequestOptions(new ImmutablePublicKeyCredentialRequestOptionsRequest(null));
        var opcoes = opcoes(padrao.getChallenge());
        String segredo = SegredosAssinatura.novoSegredo();
        banco.update("""
            INSERT INTO passkey_desafio_login(resumo, desafio, expira_em) VALUES (?, ?, now()+interval '5 minutes')
            """, SegredosAssinatura.resumo(segredo), opcoes.getChallenge().toBase64UrlString());
        return new Opcao(json.writeValueAsString(opcoes), sessoes.cookie(COOKIE_DESAFIO, segredo, Duration.ofMinutes(5)).toString());
    }

    String autenticar(HttpServletRequest pedido, String corpo) {
        String segredo = SessaoPasskey.lerCookie(pedido, COOKIE_DESAFIO);
        if (segredo == null) throw recusado();
        List<String> desafios = banco.queryForList("""
            DELETE FROM passkey_desafio_login WHERE resumo=? AND expira_em>now() RETURNING desafio
            """, String.class, SegredosAssinatura.resumo(segredo));
        if (desafios.isEmpty()) throw recusado();
        PublicKeyCredential<AuthenticatorAssertionResponse> credencial;
        try {
            credencial = json.readValue(corpo, new TypeReference<PublicKeyCredential<AuthenticatorAssertionResponse>>() {});
        } catch (tools.jackson.core.JacksonException | IllegalArgumentException erro) {
            throw recusado();
        }
        if (credencial == null || credencial.getRawId() == null || credencial.getResponse() == null) throw recusado();
        String id = credencial.getRawId().toBase64UrlString();
        if (id.isBlank() || id.length() > 1400) throw recusado();
        return transacao.execute(estado -> {
            var usuarios = banco.queryForList("""
                SELECT u.id FROM user_credentials k
                JOIN user_entities e ON e.id=k.user_entity_user_id
                JOIN firma_identidade."Usuario" u ON e.name=('firma:' || u.id)
                JOIN firma."Cliente" c ON c.id=u."UsuarioClienteId"
                WHERE k.credential_id=? AND NOT COALESCE(u."UsuarioBloqueado",false)
                  AND COALESCE(c."ClienteStatus",true)
                FOR UPDATE OF k
                """, Integer.class, id);
            if (usuarios.isEmpty()) throw recusado();
            int usuario = usuarios.getFirst();
            try {
                var titular = operacoes.authenticate(new RelyingPartyAuthenticationRequest(
                        opcoes(Bytes.fromBase64(desafios.getFirst())), credencial));
                if (!titular.getName().equals("firma:" + usuario)
                        || !titular.getId().equals(credencial.getResponse().getUserHandle())) throw recusado();
            } catch (IllegalArgumentException | com.webauthn4j.util.exception.WebAuthnException erro) {
                throw recusado();
            }
            banco.update("INSERT INTO passkey_evento(usuario_id, acao) VALUES (?, 'LOGIN')", usuario);
            return sessoes.abrir(pedido, usuario, id);
        });
    }

    private PublicKeyCredentialRequestOptions opcoes(Bytes desafio) {
        return PublicKeyCredentialRequestOptions.builder().rpId(origem.rpId()).challenge(desafio)
                .allowCredentials(List.of()).userVerification(UserVerificationRequirement.REQUIRED)
                .timeout(Duration.ofMinutes(5)).build();
    }

    private static ResponseStatusException recusado() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Passkey recusada. Inicie o acesso novamente");
    }

    record Opcao(String json, String cookie) {}
}
