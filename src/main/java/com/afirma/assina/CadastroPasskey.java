package com.afirma.assina;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.web.webauthn.api.Bytes;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialCreationOptions;
import org.springframework.security.web.webauthn.jackson.WebauthnJacksonModule;
import org.springframework.security.web.webauthn.management.ImmutablePublicKeyCredentialCreationOptionsRequest;
import org.springframework.security.web.webauthn.management.ImmutableRelyingPartyRegistrationRequest;
import org.springframework.security.web.webauthn.management.RelyingPartyPublicKey;
import org.springframework.security.web.webauthn.management.Webauthn4JRelyingPartyOperations;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

@Service
class CadastroPasskey {
    private final JdbcTemplate banco;
    private final AcessoGlobal acesso;
    private final Webauthn4JRelyingPartyOperations operacoes;
    private final TransactionTemplate transacao;
    private final JsonMapper json = JsonMapper.builder().addModule(new WebauthnJacksonModule()).build();

    CadastroPasskey(JdbcTemplate banco, Webauthn4JRelyingPartyOperations operacoes, TransactionTemplate transacao, AcessoGlobal acesso) {
        this.banco = banco;
        this.acesso = acesso;
        this.operacoes = operacoes;
        this.transacao = transacao;
    }

    String opcoes(String convite) {
        String resumo = resumo(convite);
        return transacao.execute(estado -> {
            int usuario = usuarioDoConvite(resumo);
            var opcoes = criarOpcoes(usuario);
            banco.update("""
                UPDATE "GLOBAL" SET "GlobalConvitesPasskey" = jsonb_set("GlobalConvitesPasskey",
                    ARRAY[CAST(? AS text)], ("GlobalConvitesPasskey" -> CAST(? AS text)) ||
                    jsonb_build_object('desafio', CAST(? AS text), 'desafio_expira_em', now()+interval '5 minutes'))
                WHERE "GlobalId"=?
                """, resumo, resumo, opcoes.getChallenge().toBase64UrlString(), usuario);
            return json.writeValueAsString(opcoes);
        });
    }

    Registro cadastrar(String convite, String corpo) {
        String resumo = resumo(convite);
        var desafios = banco.queryForList("""
            WITH original AS (
                SELECT "GlobalId", "GlobalConvitesPasskey" -> CAST(? AS text) AS convite
                FROM "GLOBAL" WHERE jsonb_exists("GlobalConvitesPasskey", ?) FOR UPDATE
            )
            UPDATE "GLOBAL" g SET "GlobalConvitesPasskey" = jsonb_set(g."GlobalConvitesPasskey",
                ARRAY[CAST(? AS text)], original.convite - 'desafio' - 'desafio_expira_em')
            FROM original WHERE g."GlobalId"=original."GlobalId"
                AND (original.convite->>'expira_em')::timestamptz > now()
                AND (original.convite->>'desafio_expira_em')::timestamptz > now()
            RETURNING original.convite->>'desafio'
            """, String.class, resumo, resumo, resumo);
        if (desafios.isEmpty()) throw conviteInvalido();
        return transacao.execute(estado -> {
            int usuario = usuarioDoConvite(resumo);
            banco.query("SELECT pg_advisory_xact_lock(72, ?)", linha -> {}, usuario);
            usuarioDoConvite(resumo);
            var atuais = criarOpcoes(usuario);
            var opcoes = PublicKeyCredentialCreationOptions.builder()
                    .rp(atuais.getRp()).user(atuais.getUser()).pubKeyCredParams(atuais.getPubKeyCredParams())
                    .authenticatorSelection(atuais.getAuthenticatorSelection())
                    .challenge(Bytes.fromBase64(desafios.getFirst())).build();
            String id;
            try {
                var credencial = json.readValue(corpo, RelyingPartyPublicKey.class);
                id = credencial.getCredential().getRawId().toBase64UrlString();
                if (id.isBlank() || id.length() > 1400) throw new IllegalArgumentException("Identificador inválido");
                banco.query("SELECT pg_advisory_xact_lock(hashtextextended(?, 71))", linha -> {}, id);
                operacoes.registerCredential(new ImmutableRelyingPartyRegistrationRequest(opcoes, credencial));
            } catch (IllegalArgumentException | tools.jackson.core.JacksonException | com.webauthn4j.util.exception.WebAuthnException erro) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Passkey inválida. Inicie o cadastro novamente");
            }
            acesso.excluirConvite(resumo);
            acesso.registrarEvento(usuario, "CADASTRADA");
            return new Registro(usuario, id);
        });
    }

    record Registro(int usuario, String credencial) {}

    private PublicKeyCredentialCreationOptions criarOpcoes(int usuario) {
        var identidade = UsernamePasswordAuthenticationToken.authenticated("firma:" + usuario, null, List.of());
        return operacoes.createPublicKeyCredentialCreationOptions(
                new ImmutablePublicKeyCredentialCreationOptionsRequest(identidade));
    }

    private int usuarioDoConvite(String resumo) {
        var usuarios = banco.queryForList("""
            SELECT "GlobalId" FROM "GLOBAL"
            WHERE (("GlobalConvitesPasskey" -> CAST(? AS text))->>'expira_em')::timestamptz>now()
              AND (NOT (("GlobalConvitesPasskey" -> CAST(? AS text))->>'por_email')::boolean
                OR "GlobalPasskeysUsuario" = '{}'::jsonb)
            FOR UPDATE
            """, Integer.class, resumo, resumo);
        if (usuarios.isEmpty()) throw conviteInvalido();
        return usuarios.getFirst();
    }

    private static String resumo(String convite) {
        if (convite == null || !convite.matches("[A-Za-z0-9_-]{43}")) throw conviteInvalido();
        return SegredosAssinatura.resumo(convite);
    }

    private static ResponseStatusException conviteInvalido() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, "Convite inválido ou vencido. Solicite um novo cadastro");
    }
}
