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
    private final AcessoGlobal acesso;
    private final Webauthn4JRelyingPartyOperations operacoes;
    private final SessaoPasskey sessoes;
    private final TransactionTemplate transacao;
    private final ConfiguracaoPasskey.OrigemPasskey origem;
    private final JsonMapper json = JsonMapper.builder().addModule(new WebauthnJacksonModule()).build();

    LoginPasskey(JdbcTemplate banco, Webauthn4JRelyingPartyOperations operacoes,
            SessaoPasskey sessoes, TransactionTemplate transacao, ConfiguracaoPasskey.OrigemPasskey origem, AcessoGlobal acesso) {
        this.banco = banco;
        this.acesso = acesso;
        this.operacoes = operacoes;
        this.sessoes = sessoes;
        this.transacao = transacao;
        this.origem = origem;
    }

    Opcao iniciar(HttpServletRequest pedido) {
        String anterior = SessaoPasskey.lerCookie(pedido, COOKIE_DESAFIO);
        var padrao = operacoes.createCredentialRequestOptions(new ImmutablePublicKeyCredentialRequestOptionsRequest(null));
        var opcoes = opcoes(padrao.getChallenge());
        String segredo = SegredosAssinatura.novoSegredo();
        banco.update("""
            UPDATE "GLOBAL" SET "GlobalDesafiosLogin" =
                COALESCE((SELECT jsonb_object_agg(chave, valor) FROM jsonb_each("GlobalDesafiosLogin") AS item(chave, valor)
                          WHERE (valor->>'expira_em')::timestamptz > now() AND chave<>?), '{}'::jsonb)
                || jsonb_build_object(CAST(? AS text),
                    jsonb_build_object('desafio', CAST(? AS text), 'expira_em', now()+interval '5 minutes'))
            WHERE "GlobalId"=(SELECT min("GlobalId") FROM "GLOBAL")
            """, anterior == null ? "" : SegredosAssinatura.resumo(anterior),
                SegredosAssinatura.resumo(segredo), opcoes.getChallenge().toBase64UrlString());
        return new Opcao(json.writeValueAsString(opcoes), sessoes.cookie(COOKIE_DESAFIO, segredo, Duration.ofMinutes(5)).toString());
    }

    String autenticar(HttpServletRequest pedido, String corpo) {
        String segredo = SessaoPasskey.lerCookie(pedido, COOKIE_DESAFIO);
        if (segredo == null) throw recusado();
        String resumo = SegredosAssinatura.resumo(segredo);
        List<String> desafios = banco.queryForList("""
            WITH original AS (
                SELECT "GlobalId", "GlobalDesafiosLogin" -> CAST(? AS text) AS dados
                FROM "GLOBAL" WHERE jsonb_exists("GlobalDesafiosLogin", ?) FOR UPDATE
            )
            UPDATE "GLOBAL" g SET "GlobalDesafiosLogin" = g."GlobalDesafiosLogin" - CAST(? AS text)
            FROM original WHERE g."GlobalId"=original."GlobalId" AND (original.dados->>'expira_em')::timestamptz>now()
            RETURNING original.dados->>'desafio'
            """, String.class, resumo, resumo, resumo);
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
                SELECT "GlobalId" FROM "GLOBAL"
                WHERE jsonb_exists("GlobalPasskeysUsuario", ?) FOR UPDATE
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
            acesso.registrarEvento(usuario, "LOGIN");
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
