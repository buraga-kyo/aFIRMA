package com.afirma.assina;

import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice(assignableTypes = {ControlePaginaAssinatura.class, ControlePaginaFirma.class, ControlePaginaChat.class})
public class CredenciaisTesteTrator {
    private final ConfiguracaoAcessoCompartilhado acesso;
    private final PilotoPasskey piloto;

    public CredenciaisTesteTrator(ConfiguracaoAcessoCompartilhado acesso, PilotoPasskey piloto) {
        this.acesso = acesso;
        this.piloto = piloto;
    }
    @ModelAttribute public void preparar(Model modeloPagina) {
        boolean emitir = acesso.testeLocal() && !piloto.ativo();
        modeloPagina.addAttribute("tokenTeste", emitir ? acesso.emitirTokenTeste() : "");
        modeloPagina.addAttribute("chaveTeste", emitir ? ConfiguracaoAcessoCompartilhado.CHAVE_TESTE : "");
    }
}
