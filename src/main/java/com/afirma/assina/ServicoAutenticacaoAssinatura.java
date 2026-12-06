package com.afirma.assina;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.Instant;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ServicoAutenticacaoAssinatura {
    private final RepositorioSignatarioEnvelope pessoas;
    private final RepositorioEnvelopeAssinatura envelopes;
    private final RepositorioDesafioAssinatura desafios;
    private final ServicoEntregaAssinatura entrega;
    private final RepositorioSignatarioHistorico historicos;
    private final ServicoAutenticacaoConvites sessoes;
    private static final Set<String> CANAIS_CODIGO = Set.of("email", "whatsapp", "sms");
    private static final Set<String> METODOS = Set.of("tela", "email", "whatsapp", "sms", "selfie");
    private static final SecureRandom SORTEADOR = new SecureRandom();
    public ServicoAutenticacaoAssinatura(RepositorioSignatarioEnvelope pessoas, RepositorioEnvelopeAssinatura envelopes,
            RepositorioDesafioAssinatura desafios, ServicoEntregaAssinatura entrega, RepositorioSignatarioHistorico historicos, ServicoAutenticacaoConvites sessoes) {
        this.sessoes = sessoes;
        this.pessoas = pessoas; this.envelopes = envelopes; this.desafios = desafios; this.entrega = entrega; this.historicos = historicos;
    }
    public void configurar(SignatarioEnvelope pessoa, List<String> autenticacao, List<String> notificacao) {
        List<String> autenticacaoAtual = autenticacao == null ? List.of() : autenticacao;
        List<String> avisos = notificacao == null ? List.of() : notificacao;
        if (autenticacaoAtual.stream().anyMatch(a -> a == null || !METODOS.contains(a))
                || avisos.stream().anyMatch(a -> a == null || !CANAIS_CODIGO.contains(a))) throw erro("Método inválido");
        if ((autenticacaoAtual.contains("email") || avisos.contains("email")) && pessoa.getEmail().isBlank()) throw erro("Informe e-mail para o canal selecionado");
        if ((autenticacaoAtual.contains("whatsapp") || avisos.contains("whatsapp")) && (pessoa.getWhatsapp() == null
                || DadosPessoaisSignatario.whatsapp(pessoa.getWhatsapp()).isEmpty())) throw erro("Informe WhatsApp válido para o canal selecionado");
        if (autenticacaoAtual.contains("sms") || avisos.contains("sms")) {
            if (DadosPessoaisSignatario.whatsapp(pessoa.getWhatsapp()).isEmpty()) throw erro("Informe um celular para SMS");
            if (!entrega.smsDisponivel())
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Gateway SMS não configurado");
        }
        if ((autenticacaoAtual.contains("email") || avisos.contains("email")) && !entrega.disponivel())
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Entrega por e-mail não configurada");
        if ((autenticacaoAtual.contains("whatsapp") || avisos.contains("whatsapp")) && !entrega.whatsappDisponivel())
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Entrega por WhatsApp não configurada");
        pessoa.setFormaDeAutenticacao(List.copyOf(autenticacaoAtual)); pessoa.setFormaDeNotificacao(List.copyOf(avisos));
    }
    private SignatarioEnvelope buscarConvite(String token) {
        if (token == null || !token.matches("[A-Za-z0-9_-]{43}")) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return pessoas.findByResumoConvite(hash(token)).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
    private SignatarioEnvelope convite(String token) {
        var pessoa = buscarConvite(token);
        var ambiente = envelopes.findById(pessoa.getEnvelopeId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (ambiente.getExcluidoEm() != null || ambiente.getCanceladoEm() != null || ambiente.getFinalizadoEm() != null
                || pessoa.getAssinadoEm() != null || Instant.now().isAfter(ambiente.getExpiraEm()))
            throw new ResponseStatusException(HttpStatus.GONE, "Convite encerrado");
        return pessoa;
    }
    @Transactional
    public void enviarCodigo(String token, String canal) {
        enviarCodigo(token, canal, null, null);
    }
    @Transactional
    public void enviarCodigo(String token, String canal, String ip, String dispositivo) {
        var pessoa = convite(token);
        if (pessoa.getFormaDeAutenticacao() == null || !pessoa.getFormaDeAutenticacao().contains(canal)
                || !CANAIS_CODIGO.contains(canal)) throw erro("Canal não solicitado neste convite");
        // Serializa também a primeira emissão, quando ainda não existe um desafio.
        pessoas.buscarConviteParaAssinar(pessoa.getResumoConvite()).orElseThrow();
        String id = pessoa.getId() + ":" + canal;
        var anterior = desafios.bloquear(id);
        if (anterior.isPresent() && anterior.get().getEnviadoEm().plusSeconds(60).isAfter(Instant.now()))
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Aguarde um minuto antes de reenviar");
        String codigo = String.format("%06d", SORTEADOR.nextInt(1_000_000));
        entrega.enviar(canal, canal.equals("email") ? pessoa.getEmail() : pessoa.getWhatsapp(), "codigo", codigo);
        desafios.save(new DesafioAssinatura(pessoa.getId(), canal, hash(id + ":" + codigo)));
        historicos.save(new SignatarioHistorico(pessoa.getId(), "aguardando_codigo", "codigo_enviado_" + canal, ip, dispositivo));
    }
    @Transactional
    public boolean verificarCodigo(String token, String canal, String codigo) {
        return verificarCodigo(token, canal, codigo, null, null);
    }
    @Transactional
    public boolean verificarCodigo(String token, String canal, String codigo, String ip, String dispositivo) {
        var pessoa = convite(token);
        if (!CANAIS_CODIGO.contains(canal) || codigo == null || !codigo.matches("[0-9]{6}")) return false;
        String id = pessoa.getId() + ":" + canal;
        if (pessoa.getFormaDeAutenticacao() == null || !pessoa.getFormaDeAutenticacao().contains(canal)) return false;
        boolean valido = desafios.bloquear(id).map(d -> d.verificar(hash(id + ":" + codigo))).orElse(false);
        historicos.save(new SignatarioHistorico(pessoa.getId(), valido ? "autenticado" : "codigo_recusado",
            (valido ? "codigo_validado_" : "codigo_recusado_") + canal, ip, dispositivo));
        return valido;
    }
    public void exigirVerificacao(SignatarioEnvelope pessoa) {
        exigirCanais(pessoa, Set.of());
    }

    public void exigirVerificacaoComAcessoConfirmado(SignatarioEnvelope pessoa,
            ServicoAutenticacaoConvites.Sessao sessao) {
        // A sessão do convite já comprova o e-mail. Só reaproveita essa confirmação
        // depois de conferir no banco o participante, o prazo e a revogação da sessão.
        sessoes.conferirSessaoParaAceite(pessoa.getId(), sessao);
        exigirCanais(pessoa, Set.of("email"));
    }

    private void exigirCanais(SignatarioEnvelope pessoa, Set<String> confirmadosNoAcesso) {
        for (String canal : pessoa.getFormaDeAutenticacao() == null ? List.<String>of() : pessoa.getFormaDeAutenticacao()) {
            if (CANAIS_CODIGO.contains(canal) && !confirmadosNoAcesso.contains(canal)
                    && !desafios.findById(pessoa.getId() + ":" + canal).map(DesafioAssinatura::valido).orElse(false)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Valide o código por " + ("sms".equals(canal) ? "SMS" : canal) + " antes de assinar");
            }
        }
    }
    @Transactional
    public List<Notificacao> notificar(UUID envelopeId, String criador, List<String> tokens, String origem) {
        var envelope = envelopes.buscarParaFinalizar(envelopeId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!envelope.getCriador().equals(criador) || envelope.getExcluidoEm() != null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        if (envelope.getCanceladoEm() != null || envelope.getFinalizadoEm() != null || !Instant.now().isBefore(envelope.getExpiraEm()))
            throw new ResponseStatusException(HttpStatus.GONE, "Envelope encerrado");
        if (tokens == null || tokens.size() > 20) throw erro("Lista de convites inválida");
        var destinatarios = tokens.stream().distinct().map(token -> Map.entry(token, buscarConvite(token))).toList();
        for (var destinatario : destinatarios) {
            var pessoa = destinatario.getValue();
            if (!pessoa.getEnvelopeId().equals(envelopeId)) throw erro("Convite de outro envelope");
        }
        List<Notificacao> resultado = new ArrayList<>();
        for (var destinatario : destinatarios) {
            var pessoa = destinatario.getValue();
            if (pessoa.getAssinadoEm() != null || pessoa.getRecusadoEm() != null) continue;
            String token = destinatario.getKey();
            Set<String> enviados = new HashSet<>();
            for (var evento : historicos.findBySignatarioIdOrderByCriadoEmAscIdAsc(pessoa.getId())) {
                if ("convite_substituido".equals(evento.getAcao())) enviados.clear();
                else if (evento.getAcao().startsWith("convite_enviado_")) enviados.add(evento.getAcao());
            }
            for (String canal : pessoa.getFormaDeNotificacao() == null ? List.<String>of() : pessoa.getFormaDeNotificacao()) {
                if (enviados.contains("convite_enviado_" + canal)) {
                    resultado.add(new Notificacao(pessoa.getNome(), canal, true));
                    continue;
                }
                boolean enviado;
                try {
                    entrega.enviar(canal, canal.equals("email") ? pessoa.getEmail() : pessoa.getWhatsapp(), "convite", origem + "/convite/" + token);
                    enviado = true;
                } catch (RuntimeException falhaEntrega) { enviado = false; }
                historicos.save(new SignatarioHistorico(pessoa.getId(), enviado ? "notificado" : "falha_entrega",
                    (enviado ? "convite_enviado_" : "convite_nao_enviado_") + canal, null, null));
                resultado.add(new Notificacao(pessoa.getNome(), canal, enviado));
            }
        }
        return resultado;
    }
    private String hash(String texto) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
    private ResponseStatusException erro(String texto) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, texto); }
    public record Notificacao(String nome, String canal, boolean enviado) {}
}
