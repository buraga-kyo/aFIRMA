package com.afirma.assina;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestBody;
import tools.jackson.databind.JsonNode;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Controller
class ControleInstalacao {
    private static final String COOKIE_CADASTRO = "afirma_instalacao_passkey";
    private final ServicoInstalacao instalacao;
    private final WhatsappInstalacao whatsapp;
    private final ReinicioAmbienteInstalacao reinicioAmbiente;
    private final CadastroPasskey cadastroPasskey;
    private final ConfiguracaoPasskey.OrigemPasskey origem;
    private final AcessoInstalacaoLocal acessoLocal;
    private final SessaoPasskey sessoes;
    private final ObjectMapper json;

    @Value("${APP_INSTALACAO_DOCUSEAL_PUBLICO:}")
    private String docusealPublico;

    @Value("${APP_INSTALACAO_CHATWOOT_PUBLICO:}")
    private String chatwootPublico;

    @Value("${APP_INSTALACAO_MATHESAR_PUBLICO:}")
    private String mathesarPublico;

    @Value("${APP_INSTALACAO_SMS_ANDROID:}")
    private String smsAndroid;

    @Value("${APP_INSTALACAO_SMS_TOKEN:}")
    private String smsToken;

    ControleInstalacao(ServicoInstalacao instalacao, ConfiguracaoPasskey.OrigemPasskey origem,
            AcessoInstalacaoLocal acessoLocal, SessaoPasskey sessoes, ObjectMapper json,
            CadastroPasskey cadastroPasskey, WhatsappInstalacao whatsapp, ReinicioAmbienteInstalacao reinicioAmbiente) {
        this.instalacao = instalacao;
        this.whatsapp = whatsapp;
        this.reinicioAmbiente = reinicioAmbiente;
        this.origem = origem;
        this.acessoLocal = acessoLocal;
        this.sessoes = sessoes;
        this.json = json;
        this.cadastroPasskey = cadastroPasskey;
    }

    @GetMapping("/instalacao")
    String pagina(Model modelo, HttpServletRequest pedido, HttpServletResponse resposta) {
        exigirAcessoLocal(pedido);
        resposta.setHeader(HttpHeaders.CACHE_CONTROL, CacheControl.noStore().getHeaderValue());
        var sessao = sessoes.buscar(pedido);
        if (!instalacao.exigeAcessoAdministrativo() || sessao != null) {
            modelo.addAttribute("smsAndroid", smsAndroid);
            modelo.addAttribute("smsToken", smsToken);
        }
        modelo.addAttribute("reinicioAmbienteDisponivel", reinicioAmbiente.disponivel());
        modelo.addAttribute("docusealPublico", docusealPublico);
        modelo.addAttribute("chatwootPublico", chatwootPublico);
        modelo.addAttribute("reinicioChatwootDisponivel", instalacao.reinicioChatwootDisponivel());
        modelo.addAttribute("mathesarPublico", mathesarPublico);
        return "paginas/acesso/instalacao";
    }

    @PostMapping("/api/instalacao/estado")
    ResponseEntity<ServicoInstalacao.Situacao> estado(
            @RequestHeader(name = "Origin", required = false) String origemPedido,
            HttpServletRequest pedido) {
        autorizar(origemPedido, pedido);
        return semCache(instalacao.situacao());
    }

    @PostMapping("/api/instalacao/reiniciar")
    ResponseEntity<java.util.Map<String, String>> reiniciar(
            @RequestHeader(name = "Origin", required = false) String origemPedido,
            HttpServletRequest pedido) {
        autorizar(origemPedido, pedido);
        String comando = "estado".equals(pedido.getParameter("acao")) ? "ESTADO" : "REINICIAR";
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(java.util.Map.of("estado", reinicioAmbiente.consultar(comando)));
    }

    @PostMapping(value = "/api/instalacao", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<ServicoInstalacao.Situacao> executar(
            @RequestHeader(name = "Origin", required = false) String origemPedido,
            HttpServletRequest pedido) throws IOException {
        autorizar(origemPedido, pedido);
        byte[] dados = pedido.getInputStream().readNBytes(8193);
        if (dados.length > 8192)
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "O cadastro excede o tamanho permitido.");
        ServicoInstalacao.Pedido entrada;
        try {
            entrada = json.readValue(dados, ServicoInstalacao.Pedido.class);
        } catch (JacksonException erro) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cadastro inválido.");
        }
        if (entrada == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cadastro inválido.");
        return semCache(instalacao.executar(entrada));
    }

    @PostMapping(value = "/api/instalacao/sms", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<TesteSms> testarSms(
            @RequestHeader(name = "Origin", required = false) String origemPedido, HttpServletRequest pedido,
            @RequestBody CredenciaisSms credenciais) {
        autorizar(origemPedido, pedido);
        var resultado = instalacao.testarSms(credenciais.usuarioSms(), credenciais.senhaSms());
        boolean conectado = "PRONTO".equals(resultado.estado());
        String mensagem = conectado ? "Conexão confirmada. O servidor SMS reconheceu seu Android." : resultado.motivo();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new TesteSms(conectado, mensagem));
    }

    private record CredenciaisSms(String usuarioSms, String senhaSms) {}
    private record TesteSms(boolean conectado, String mensagem) {}

    @PostMapping(value = "/api/instalacao/whatsapp", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<WhatsappInstalacao.Situacao> whatsapp(
            @RequestHeader(name = "Origin", required = false) String origemPedido, HttpServletRequest pedido,
            @RequestBody PedidoWhatsapp operacao) {
        autorizar(origemPedido, pedido);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(whatsapp.operar(operacao.acao()));
    }

    private record PedidoWhatsapp(String acao) {}

    @PostMapping(value = "/api/instalacao/chatwoot", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<ServicoInstalacao.VinculoChatwoot> vincularChatwoot(
            @RequestHeader(name = "Origin", required = false) String origemPedido, HttpServletRequest pedido,
            @RequestBody ServicoInstalacao.PedidoChatwoot credenciais) {
        autorizar(origemPedido, pedido);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(instalacao.vincularChatwoot(credenciais));
    }

    @PostMapping(value = "/api/instalacao/chatwoot/reiniciar", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<ServicoInstalacao.Situacao> reiniciarChatwoot(
            @RequestHeader(name = "Origin", required = false) String origemPedido, HttpServletRequest pedido,
            @RequestBody ConfirmacaoChatwoot confirmacao) {
        autorizar(origemPedido, pedido);
        return semCache(instalacao.reiniciarChatwoot(confirmacao == null ? null : confirmacao.texto()));
    }

    private record ConfirmacaoChatwoot(String texto) {}

    @PostMapping("/api/instalacao/passkey/opcoes")
    ResponseEntity<String> opcoesPasskey(
            @RequestHeader(name = "Origin", required = false) String origemPedido,
            HttpServletRequest pedido) {
        autorizar(origemPedido, pedido);
        String convite = instalacao.prepararPasskey();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.SET_COOKIE, sessoes.cookie(COOKIE_CADASTRO, convite, Duration.ofMinutes(5)).toString())
                .body(cadastroPasskey.opcoes(convite));
    }

    @PostMapping(value = "/api/instalacao/passkey", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<Void> cadastrarPasskey(
            @RequestHeader(name = "Origin", required = false) String origemPedido,
            @RequestBody JsonNode credencial, HttpServletRequest pedido) {
        autorizar(origemPedido, pedido);
        if (!instalacao.situacao().servicosProntos())
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Conclua a configuração dos serviços.");
        if (!credencial.isObject())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe a passkey.");
        var registro = cadastroPasskey.cadastrar(SessaoPasskey.lerCookie(pedido, COOKIE_CADASTRO), credencial.toString());
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, sessoes.abrir(pedido, registro.usuario(), registro.credencial()),
                        sessoes.cookie(COOKIE_CADASTRO, "", Duration.ZERO).toString())
                .build();
    }

    private void exigirAcessoLocal(HttpServletRequest pedido) {
        if (!acessoLocal.permitido(pedido))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Abra a instalação no próprio computador.");
    }

    private void autorizar(String origemPedido, HttpServletRequest pedido) {
        exigirAcessoLocal(pedido);
        if (!origem.aceita(origemPedido))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Origem da instalação inválida.");
        if (instalacao.exigeAcessoAdministrativo()) {
            var acesso = sessoes.buscar(pedido);
            if (acesso == null)
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Entre como administrador para continuar.");
        }
    }

    private static ResponseEntity<ServicoInstalacao.Situacao> semCache(ServicoInstalacao.Situacao dados) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(dados);
    }
}
