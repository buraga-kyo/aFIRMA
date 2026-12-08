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
    private final Webauthn4JRelyingPartyOperations operacoes;
    private final TransactionTemplate transacao;
    private final JsonMapper json = JsonMapper.builder().addModule(new WebauthnJacksonModule()).build();

    CadastroPasskey(JdbcTemplate banco, Webauthn4JRelyingPartyOperations operacoes, TransactionTemplate transacao) {
        this.banco = banco;
        this.operacoes = operacoes;
        this.transacao = transacao;
    }

    String opcoes(String convite) {
        String resumo = resumo(convite);
        return transacao.execute(estado -> {
            int usuario = usuarioDoConvite(resumo);
            var opcoes = criarOpcoes(usuario);
            banco.update("""
                UPDATE passkey_convite SET desafio=?, desafio_expira_em=now()+interval '5 minutes'
                WHERE resumo=?
                """, opcoes.getChallenge().toBase64UrlString(), resumo);
            return json.writeValueAsString(opcoes);
        });
    }

    void cadastrar(String convite, String corpo) {
        String resumo = resumo(convite);
        var desafios = banco.queryForList("""
            WITH original AS (
              SELECT resumo, desafio FROM passkey_convite
              WHERE resumo=? AND expira_em>now() AND desafio_expira_em>now()
              FOR UPDATE
            )
            UPDATE passkey_convite c SET desafio=NULL, desafio_expira_em=NULL
            FROM original WHERE c.resumo=original.resumo RETURNING original.desafio
            """, String.class, resumo);
        if (desafios.isEmpty()) throw conviteInvalido();
        transacao.executeWithoutResult(estado -> {
            int usuario = usuarioDoConvite(resumo);
            var atuais = criarOpcoes(usuario);
            var opcoes = PublicKeyCredentialCreationOptions.builder()
                    .rp(atuais.getRp()).user(atuais.getUser()).pubKeyCredParams(atuais.getPubKeyCredParams())
                    .authenticatorSelection(atuais.getAuthenticatorSelection())
                    .challenge(Bytes.fromBase64(desafios.getFirst())).build();
            try {
                var credencial = json.readValue(corpo, RelyingPartyPublicKey.class);
                String id = credencial.getCredential().getRawId().toBase64UrlString();
                if (id.isBlank() || id.length() > 1400) throw new IllegalArgumentException("Identificador inválido");
                banco.query("SELECT pg_advisory_xact_lock(hashtextextended(?, 71))", linha -> {}, id);
                operacoes.registerCredential(new ImmutableRelyingPartyRegistrationRequest(opcoes, credencial));
            } catch (IllegalArgumentException | tools.jackson.core.JacksonException | com.webauthn4j.util.exception.WebAuthnException erro) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Passkey inválida. Inicie o cadastro novamente");
            }
            banco.update("DELETE FROM passkey_convite WHERE resumo=?", resumo);
            banco.update("INSERT INTO passkey_evento(usuario_id, acao) VALUES (?, 'CADASTRADA')", usuario);
        });
    }

    private PublicKeyCredentialCreationOptions criarOpcoes(int usuario) {
        var identidade = UsernamePasswordAuthenticationToken.authenticated("firma:" + usuario, null, List.of());
        return operacoes.createPublicKeyCredentialCreationOptions(
                new ImmutablePublicKeyCredentialCreationOptionsRequest(identidade));
    }

    private int usuarioDoConvite(String resumo) {
        var usuarios = banco.queryForList("""
            SELECT u.id FROM passkey_convite p
            JOIN firma_identidade."Usuario" u ON u.id=p.usuario_id
            JOIN firma."Cliente" c ON c.id=u."UsuarioClienteId"
            WHERE p.resumo=? AND p.expira_em>now()
              AND NOT COALESCE(u."UsuarioBloqueado", false) AND COALESCE(c."ClienteStatus", true)
              AND (NOT p.por_email OR NOT EXISTS (
                SELECT 1 FROM user_credentials k JOIN user_entities e ON e.id=k.user_entity_user_id
                WHERE e.name=('firma:' || u.id)))
            FOR UPDATE OF p
            """, Integer.class, resumo);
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
