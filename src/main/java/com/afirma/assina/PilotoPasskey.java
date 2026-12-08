package com.afirma.assina;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@Component
@ControllerAdvice
class PilotoPasskey {
    private final boolean ativo;

    PilotoPasskey(@Value("${APP_PASSKEY_NAVEGADOR:false}") boolean ativo, ConfiguracaoPasskey.OrigemPasskey origem) {
        if (ativo && origem.endereco().isEmpty()) {
            throw new IllegalArgumentException("Configure APP_PASSKEY_ORIGEM antes de ativar o acesso pelo navegador");
        }
        this.ativo = ativo;
    }

    @ModelAttribute("passkeyNavegador")
    boolean ativo() { return ativo; }
}
