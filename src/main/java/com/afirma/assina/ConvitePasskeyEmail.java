package com.afirma.assina;

import java.util.Locale;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
class ConvitePasskeyEmail {
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger(ConvitePasskeyEmail.class);
    private final JdbcTemplate banco;
    private final AcessoGlobal acesso;
    private final TransactionTemplate transacao;
    private final TaskExecutor executor;
    private final EnviadorCodigoConvite smtp;
    private final ConfiguracaoPasskey.OrigemPasskey origem;

    ConvitePasskeyEmail(JdbcTemplate banco, TransactionTemplate transacao,
            @Qualifier("applicationTaskExecutor") TaskExecutor executor,
            EnviadorCodigoConvite smtp, ConfiguracaoPasskey.OrigemPasskey origem, AcessoGlobal acesso) {
        this.banco = banco;
        this.acesso = acesso;
        this.transacao = transacao;
        this.executor = executor;
        this.smtp = smtp;
        this.origem = origem;
    }

    void solicitar(String endereco) {
        String email = endereco == null ? "" : endereco.strip().toLowerCase(Locale.ROOT);
        if (email.length() > 200 || !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe um e-mail válido");
        }
        if (!smtp.configurado()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Envio indisponível");
        executor.execute(() -> {
            try {
                var convite = transacao.execute(estado -> emitir(email));
                if (convite == null) return;
                try {
                    smtp.enviarMensagem(convite.email(), "Cadastre sua passkey da aFIRMA",
                            "Abra este link em até 15 minutos para cadastrar sua primeira passkey.\n\n"
                            + origem.endereco() + "/entrar?cadastro#convite=" + convite.segredo()
                            + "\n\nSe você não pediu o cadastro, ignore esta mensagem.");
                } catch (RuntimeException erro) {
                    acesso.excluirConvite(SegredosAssinatura.resumo(convite.segredo()));
                    throw erro;
                }
            } catch (RuntimeException erro) {
                LOG.warn("Falha ao processar pedido de cadastro de passkey ({})", erro.getClass().getSimpleName());
            }
        });
    }

    private Convite emitir(String email) {
        var contas = banco.query("""
            SELECT "GlobalId", "GlobalEmailUsuario" FROM "GLOBAL"
            WHERE lower(btrim("GlobalEmailUsuario"))=? FOR UPDATE
            """, (linha, indice) -> new Conta(linha.getInt(1), linha.getString(2)), email);
        if (contas.size() != 1) return null;
        Conta conta = contas.getFirst();
        var elegivel = banco.queryForObject("""
            SELECT NOT EXISTS (SELECT 1 FROM user_credentials k JOIN user_entities e ON e.id=k.user_entity_user_id
                               WHERE e.name=?)
              AND NOT EXISTS (SELECT 1 FROM "GLOBAL" g CROSS JOIN LATERAL jsonb_each(g."GlobalConvitesPasskey") p
                              WHERE g."GlobalId"=? AND (p.value->>'expira_em')::timestamptz>now())
            """, Boolean.class, "firma:" + conta.id(), conta.id());
        if (!Boolean.TRUE.equals(elegivel)) return null;
        String segredo = SegredosAssinatura.novoSegredo();
        acesso.emitirConvite(conta.id(), SegredosAssinatura.resumo(segredo), 15, true);
        acesso.registrarEvento(conta.id(), "CONVITE_EMITIDO_EMAIL");
        return new Convite(conta.email(), segredo);
    }

    private record Conta(int id, String email) {}
    private record Convite(String email, String segredo) {}
}
