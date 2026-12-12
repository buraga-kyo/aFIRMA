package com.afirma.assina;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
class ServicoInstalacao {
    private static final List<String> SERVICOS = List.of("docuseal", "chatwoot", "mathesar", "maily", "sms", "whatsapp");
    private final JdbcTemplate banco;
    private final AcessoGlobal acesso;
    private final WhatsappInstalacao whatsapp;
    private final TransactionTemplate transacao;
    private final ContasServicosInstalacao contas;
    private final CofreCertificadoEmpresa cofre;
    private final ReinicioChatwootInstalacao reinicioChatwoot;

    ServicoInstalacao(JdbcTemplate banco, TransactionTemplate transacao,
            ContasServicosInstalacao contas, CofreCertificadoEmpresa cofre, ReinicioChatwootInstalacao reinicioChatwoot, AcessoGlobal acesso, WhatsappInstalacao whatsapp) {
        this.banco = banco;
        this.acesso = acesso;
        this.whatsapp = whatsapp;
        this.transacao = transacao;
        this.contas = contas;
        this.cofre = cofre;
        this.reinicioChatwoot = reinicioChatwoot;
    }

    boolean abrirNoPrimeiroAcesso() {
        return !exigeAcessoAdministrativo();
    }

    boolean exigeAcessoAdministrativo() {
        return Boolean.TRUE.equals(banco.queryForObject("""
            SELECT EXISTS (SELECT 1 FROM "GLOBAL" WHERE "GlobalPasskeysUsuario" <> '{}'::jsonb)
            """, Boolean.class));
    }

    Situacao situacao() {
        var dados = carregar();
        var etapas = new ArrayList<Etapa>();
        etapas.add(daFirma(dados));
        for (String servico : SERVICOS) {
            var gravadas = banco.query("""
                SELECT dados->>'estado' AS estado, dados->>'identificador' AS identificador, dados->>'motivo' AS motivo
                FROM (SELECT "GlobalServicosInstalacao" -> CAST(? AS text) AS dados
                    FROM "GLOBAL" WHERE "GlobalId"=?) conta
                WHERE dados IS NOT NULL
                """, (linha, indice) -> new Etapa(servico, linha.getString("estado"),
                    linha.getString("identificador"), linha.getString("motivo")), servico,
                    dados == null ? null : dados.administrador());
            etapas.add(gravadas.isEmpty() ? new Etapa(servico, "PENDENTE", null, null) : gravadas.getFirst());
        }
        return new Situacao(dados == null ? null : dados.cadastro(), etapas,
                etapas.stream().allMatch(Etapa::resolvida),
                dados != null && etapas.stream().skip(1).allMatch(Etapa::resolvida));
    }

    ContasServicosInstalacao.Resultado testarSms(String usuarioSms, String senha) {
        String usuario = usuarioSms == null ? "" : usuarioSms.strip();
        if (!usuario.matches("[A-Za-z0-9@.+_-]{1,63}") || senha == null || senha.isBlank() || senha.length() > 256) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cole o Username e o Password exibidos no SMS Gateway.");
        }
        return contas.verificarSms(usuario, senha);
    }

    Situacao executar(Pedido pedido) {
        return transacao.execute(estado -> {
            bloquear();
            var atual = situacao();
            if (atual.concluida()) return atual;

            validarSenha(pedido.senha());
            var smsAtual = atual.etapas().stream().filter(etapa -> "sms".equals(etapa.servico()))
                    .findFirst().orElseThrow();
            boolean configurarSms = !pedido.pularAndroid()
                    && (!"PRONTO".equals(smsAtual.estado()) || (pedido.senhaSms() != null && !pedido.senhaSms().isEmpty()));
            String usuarioSms = pedido.usuarioSms() == null ? "" : pedido.usuarioSms().strip();
            var dados = inicializar(pedido, atual);
            if (pedido.pularAndroid() && !smsAtual.resolvida()) {
                gravar(dados.administrador(), "sms", new ContasServicosInstalacao.Resultado("DISPENSADO", null, null));
            } else if (configurarSms) {
                var sms = testarSms(usuarioSms, pedido.senhaSms());
                if (!"PRONTO".equals(sms.estado()) && "PRONTO".equals(smsAtual.estado())) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, sms.motivo());
                }
                gravar(dados.administrador(), "sms", sms);
                if (!"PRONTO".equals(sms.estado())) return situacao();
                cofre.guardarCredencialSms(dados.administrador(), usuarioSms, pedido.senhaSms());
            }
            if (atual.etapas().stream().noneMatch(etapa -> "whatsapp".equals(etapa.servico()) && etapa.resolvida())) {
                gravar(dados.administrador(), "whatsapp", whatsapp.confirmar(pedido.whatsappConectado()));
            }
            for (String servico : SERVICOS) {
                if (servico.equals("sms") || servico.equals("whatsapp")) continue;
                if (atual.etapas().stream().noneMatch(etapa -> servico.equals(etapa.servico()) && etapa.resolvida())) {
                    gravar(dados.administrador(), servico, contas.criar(servico, dados.cadastro(), pedido.senha()));
                }
            }
            return situacao();
        });
    }

    VinculoChatwoot vincularChatwoot(PedidoChatwoot pedido) {
        if (pedido == null || pedido.senha() == null || pedido.senha().isEmpty() || pedido.senha().length() > 1024) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe o e-mail e a senha do Chatwoot.");
        }
        String email = campo(pedido.email(), 200).toLowerCase(Locale.ROOT);
        if (!email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Confira o e-mail do Chatwoot.");
        }
        return transacao.execute(estado -> {
            bloquear();
            var dados = carregarChatwootBloqueado();
            var acesso = contas.autenticarChatwoot(email, pedido.senha());
            var organizacoes = acesso.organizacoes();
            if (pedido.organizacao() == null && organizacoes.size() > 1) {
                return new VinculoChatwoot(organizacoes, null);
            }
            var organizacao = pedido.organizacao() == null ? organizacoes.getFirst() : organizacoes.stream()
                    .filter(opcao -> opcao.id() == pedido.organizacao())
                    .findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
                            "Escolha uma organização ativa que você administra."));
            gravar(dados.administrador(), "chatwoot",
                    new ContasServicosInstalacao.Resultado("PRONTO", email, null, organizacao.id(), acesso.usuario()));
            return new VinculoChatwoot(List.of(), situacao());
        });
    }

    boolean reinicioChatwootDisponivel() {
        return reinicioChatwoot.disponivel();
    }

    Situacao reiniciarChatwoot(String confirmacao) {
        if (!"APAGAR CHATWOOT".equals(confirmacao)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Digite APAGAR CHATWOOT para confirmar.");
        }
        return transacao.execute(estado -> {
            bloquear();
            var dados = carregarChatwootBloqueado();
            reinicioChatwoot.executar();
            gravar(dados.administrador(), "chatwoot", new ContasServicosInstalacao.Resultado("PENDENTE", null, null));
            return situacao();
        });
    }

    private Instalacao carregarChatwootBloqueado() {
        var dados = carregar();
        if (dados == null || situacao().etapas().stream().noneMatch(etapa ->
                "chatwoot".equals(etapa.servico()) && "BLOQUEADO".equals(etapa.estado()))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A configuração do Chatwoot não está bloqueada.");
        }
        return dados;
    }

    String prepararPasskey() {
        return transacao.execute(estado -> {
            bloquear();
            var dados = carregar();
            if (dados == null)
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Cadastre o primeiro administrador.");
            if (exigeAcessoAdministrativo() || !situacao().servicosProntos()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Conclua a configuração dos serviços.");
            }
            String segredo = SegredosAssinatura.novoSegredo();
            acesso.emitirConvite(dados.administrador(), SegredosAssinatura.resumo(segredo), 5, true);
            return segredo;
        });
    }

    private Instalacao inicializar(Pedido pedido, Situacao situacao) {
        var atual = carregar();
        String usuarioLogin = campo(pedido.usuarioLogin(), 63);
        if (!usuarioLogin.matches("[a-zA-Z0-9@.+_-]+")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Confira o usuário.");
        }
        if (atual != null) {
            var anterior = atual.cadastro();
            if (usuarioLogin.equals(anterior.usuarioLogin())) return atual;
            if (situacao.etapas().stream().anyMatch(etapa -> "PRONTO".equals(etapa.estado())
                    && "mathesar".equals(etapa.servico()))) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "O usuário já está associado a um serviço pronto.");
            }
            banco.update("""
                UPDATE "GLOBAL" SET "GlobalUsuarioLogin"=? WHERE "GlobalId"=?
                """, usuarioLogin, atual.administrador());
            return new Instalacao(atual.administrador(),
                    new Cadastro(anterior.nome(), anterior.sobrenome(), anterior.email(), usuarioLogin));
        }

        var cadastro = new Cadastro(campo(pedido.nome(), 50), campo(pedido.sobrenome(), 50),
                campo(pedido.email(), 200).toLowerCase(Locale.ROOT), usuarioLogin);
        if (cadastro.nome().length() + cadastro.sobrenome().length() > 99
                || !cadastro.email().matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Confira o e-mail e o usuário.");
        }
        int administrador = banco.queryForObject("""
            INSERT INTO "GLOBAL" ("GlobalNomeUsuario", "GlobalSobrenomeUsuario", "GlobalEmailUsuario", "GlobalUsuarioLogin")
            VALUES (?, ?, ?, ?) RETURNING "GlobalId"
            """, Integer.class, cadastro.nome(), cadastro.sobrenome(), cadastro.email(), cadastro.usuarioLogin());
        return new Instalacao(administrador, cadastro);
    }

    private void gravar(int administrador, String servico, ContasServicosInstalacao.Resultado resultado) {
        banco.update("""
            UPDATE "GLOBAL" SET "GlobalServicosInstalacao" = jsonb_set("GlobalServicosInstalacao", ARRAY[CAST(? AS text)],
                jsonb_build_object('estado', CAST(? AS text), 'identificador', CAST(? AS text), 'motivo', CAST(? AS text),
                    'organizacao', CAST(? AS bigint), 'usuario', CAST(? AS bigint)))
            WHERE "GlobalId"=?
            """, servico, resultado.estado(), resultado.identificador(), resultado.motivo(),
                resultado.organizacao(), resultado.usuario(), administrador);
    }

    private Instalacao carregar() {
        return banco.query("""
            SELECT "GlobalId", "GlobalNomeUsuario", "GlobalSobrenomeUsuario", "GlobalEmailUsuario", "GlobalUsuarioLogin"
            FROM "GLOBAL" ORDER BY "GlobalId" LIMIT 1
            """, (linha, indice) -> new Instalacao(linha.getInt(1), new Cadastro(
                linha.getString(2), linha.getString(3), linha.getString(4), linha.getString(5))))
                .stream().findFirst().orElse(null);
    }

    private Etapa daFirma(Instalacao dados) {
        if (dados == null) return new Etapa("firma", "PENDENTE", null, null);
        boolean passkey = exigeAcessoAdministrativo();
        return new Etapa("firma", passkey ? "PRONTO" : "PENDENTE", dados.cadastro().email(),
                passkey ? null : "Cadastre a passkey da conta já criada para habilitar o login.");
    }

    private void bloquear() {
        banco.query("SELECT pg_advisory_xact_lock(300, 1)", linha -> {});
    }

    private static String campo(String dado, int maximo) {
        if (dado == null || dado.isBlank() || dado.length() > maximo || dado.matches("(?s).*\\p{Cc}.*"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Preencha os dados do primeiro administrador.");
        return dado.strip();
    }

    private static void validarSenha(String senha) {
        if (senha == null || senha.isBlank() || senha.length() < 14)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use pelo menos 14 caracteres.");
        if (senha.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A senha é longa demais. Use uma senha mais curta.");
    }

    record Pedido(String nome, String sobrenome, String email, String usuarioLogin,
                  String senha, boolean pularAndroid, boolean whatsappConectado, String usuarioSms, String senhaSms) {}
    record PedidoChatwoot(String email, String senha, Long organizacao) {}
    record VinculoChatwoot(List<ContasServicosInstalacao.OrganizacaoChatwoot> organizacoes, Situacao situacao) {}
    record Cadastro(String nome, String sobrenome, String email, String usuarioLogin) {}
    record Etapa(String servico, String estado, String identificador, String motivo) {
        boolean resolvida() {
            return "PRONTO".equals(estado) || (("sms".equals(servico) || "whatsapp".equals(servico)) && "DISPENSADO".equals(estado));
        }
    }
    record Situacao(Cadastro cadastro, List<Etapa> etapas, boolean concluida, boolean servicosProntos) {}
    private record Instalacao(int administrador, Cadastro cadastro) {}
}
