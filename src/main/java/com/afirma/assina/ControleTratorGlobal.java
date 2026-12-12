package com.afirma.assina;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
class ControleTratorGlobal {
    private final SessaoPasskey sessoes;
    private final JdbcTemplate banco;

    ControleTratorGlobal(SessaoPasskey sessoes, JdbcTemplate banco) {
        this.sessoes = sessoes;
        this.banco = banco;
    }

    @GetMapping("/afirma/trator")
    String pagina(HttpServletRequest pedido, HttpServletResponse resposta, Model modelo) {
        resposta.setHeader("Cache-Control", "no-store");
        var acesso = sessoes.buscar(pedido);
        if (acesso == null) return "redirect:/entrar";

        var registros = banco.query("""
            SELECT "GlobalId", "GlobalNomeUsuario", "GlobalSobrenomeUsuario", "GlobalEmailUsuario", "GlobalUsuarioLogin"
            FROM "GLOBAL" WHERE "GlobalId"=?
            """, (linha, indice) -> new Registro(linha.getInt(1), linha.getString(2), linha.getString(3),
                linha.getString(4), linha.getString(5)), acesso.usuario());
        modelo.addAttribute("registros", registros);
        return "paginas/global/trator";
    }

    record Registro(int id, String nome, String sobrenome, String email, String usuario) {}
}
