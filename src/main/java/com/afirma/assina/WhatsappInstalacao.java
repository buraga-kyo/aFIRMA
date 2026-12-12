package com.afirma.assina;

import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
class WhatsappInstalacao {
    private final ChatTransporte transporte;
    private final UUID sessao;

    WhatsappInstalacao(ChatTransporte transporte,
            @Value("${APP_INSTALACAO_WHATSAPP_SESSAO:}") String identificador) {
        this.transporte = transporte;
        sessao = identificador.isBlank() ? null : UUID.fromString(identificador);
    }

    Situacao operar(String acao) {
        if (sessao == null || !transporte.configurado()) {
            if ("PULAR".equals(acao)) return new Situacao("DISPENSADO", "", null);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "A ponte do WhatsApp está indisponível.");
        }
        if ("CONECTAR".equals(acao)) {
            transporte.conectar(sessao);
        } else if ("PULAR".equals(acao)) {
            if (!"CONECTADO".equals(transporte.estado(sessao))) transporte.desconectar(sessao);
            return new Situacao("DISPENSADO", "", null);
        } else if (!"ESTADO".equals(acao)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ação de WhatsApp inválida.");
        }
        var resposta = transporte.conexao(sessao);
        String qr = resposta.path("qr").asText();
        return new Situacao(resposta.path("estado").asText(),
                qr.startsWith("data:image/png;base64,") ? qr : "",
                resposta.path("erro").asText(null));
    }

    ContasServicosInstalacao.Resultado confirmar(boolean conectado) {
        if (!conectado) return new ContasServicosInstalacao.Resultado("DISPENSADO", null, null);
        if (!"CONECTADO".equals(operar("ESTADO").estado())) {
            return ContasServicosInstalacao.bloqueado("Conecte o WhatsApp novamente ou pule essa configuração.");
        }
        return new ContasServicosInstalacao.Resultado("PRONTO", sessao.toString(), null);
    }

    record Situacao(String estado, String qr, String erro) {}
}
