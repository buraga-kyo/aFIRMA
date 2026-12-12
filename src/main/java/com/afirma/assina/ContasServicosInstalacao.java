package com.afirma.assina;

import java.io.IOException;
import java.net.CookieManager;
import java.net.HttpCookie;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.jsoup.Jsoup;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
class ContasServicosInstalacao {
    private final String docuseal;
    private final String docusealPublico;
    private final String chatwoot;
    private final String mathesar;
    private final String maily;
    private final String sms;
    private final ObjectMapper json;

    ContasServicosInstalacao(@Value("${APP_INSTALACAO_DOCUSEAL:}") String docuseal,
            @Value("${APP_INSTALACAO_DOCUSEAL_PUBLICO:}") String docusealPublico,
            @Value("${APP_INSTALACAO_CHATWOOT:}") String chatwoot,
            @Value("${APP_INSTALACAO_MATHESAR:}") String mathesar,
            @Value("${APP_MAILY_URL_INTERNA:}") String maily,
            @Value("${APP_ASSINATURAS_SMS_URL:}") String sms, ObjectMapper json) {
        this.docuseal = docuseal;
        this.docusealPublico = docusealPublico;
        this.chatwoot = chatwoot;
        this.mathesar = mathesar;
        this.maily = maily;
        this.sms = sms;
        this.json = json;
    }

    Resultado criar(String servico, ServicoInstalacao.Cadastro cadastro, String senha) {
        try {
            return switch (servico) {
                case "docuseal" -> criarDocuseal(cadastro, senha);
                case "chatwoot" -> criarChatwoot(cadastro, senha);
                case "mathesar" -> criarMathesar(cadastro, senha);
                case "maily" -> verificarMaily();
                default -> throw new IllegalArgumentException("Serviço desconhecido");
            };
        } catch (IOException | IllegalArgumentException erro) {
            return bloqueado("O serviço ficou indisponível ou recusou a configuração.");
        } catch (InterruptedException erro) {
            Thread.currentThread().interrupt();
            return bloqueado("A tentativa foi interrompida.");
        }
    }

    private Resultado criarDocuseal(ServicoInstalacao.Cadastro cadastro, String senha)
            throws IOException, InterruptedException {
        if (docuseal.isBlank() || docusealPublico.isBlank()) return semEndereco();
        var sessao = new Sessao(docuseal);
        var formulario = sessao.formulario("/setup", "authenticity_token");
        if (formulario == null) {
            var login = sessao.formulario("/sign_in", "authenticity_token");
            if (login == null) return jaConfigurado();
            // O próprio DocuSeal confirma a autenticação antes de vincular uma conta existente.
            var resposta = sessao.enviar(login, Map.of("user[email]", cadastro.email(), "user[password]", senha));
            return sessao.temCookieComPrefixo("remember_user_token")
                    || sessao.autenticado(resposta, "/sign_in", "/setup")
                    ? pronto(cadastro.email()) : jaConfigurado();
        }
        var resposta = sessao.enviar(formulario, Map.of("user[first_name]", cadastro.nome(),
                "user[last_name]", cadastro.sobrenome(), "user[email]", cadastro.email(),
                "user[password]", senha, "account[name]", "aFIRMA", "account[locale]", "pt-PT",
                "encrypted_config[value]", docusealPublico));
        return redirecionouPara(resposta, "/newsletter") ? pronto(cadastro.email()) : recusado();
    }

    private Resultado criarChatwoot(ServicoInstalacao.Cadastro cadastro, String senha)
            throws IOException, InterruptedException {
        if (chatwoot.isBlank()) return semEndereco();
        var sessao = new Sessao(chatwoot);
        var formulario = sessao.formulario("/installation/onboarding", "authenticity_token");
        String motivoCadastro = null;
        if (formulario != null) {
            if (!senhaCompativelChatwoot(senha)) {
                return bloqueado("Para criar a conta do Chatwoot, inclua maiúscula, minúscula, número e símbolo na senha.");
            }
            sessao.enviar(formulario, Map.of("user[name]", cadastro.nome() + " " + cadastro.sobrenome(),
                    "user[company]", "aFIRMA", "user[email]", cadastro.email(), "user[password]", senha));
            motivoCadastro = sessao.motivoCadastroChatwoot();
        }
        var resposta = sessao.enviarJson("/auth/sign_in", json.writeValueAsString(
                Map.of("email", cadastro.email(), "password", senha)));
        if (resposta.statusCode() == 200 && resposta.headers().firstValue("access-token").isPresent()) {
            return pronto(cadastro.email());
        }
        if (resposta.statusCode() == 401 || resposta.statusCode() == 403) {
            return formulario == null
                    ? bloqueado("O Chatwoot não abriu o cadastro inicial e recusou o login com os dados do guia.")
                    : bloqueado(motivoCadastro);
        }
        return bloqueado("O Chatwoot não confirmou o login após o cadastro. Tente novamente.");
    }

    private static boolean senhaCompativelChatwoot(String senha) {
        String simbolos = "!@#$%^&*()_+-=[]{}|'\"/\\.,`<>:;?~";
        return senha.chars().anyMatch(c -> c >= 'A' && c <= 'Z')
                && senha.chars().anyMatch(c -> c >= 'a' && c <= 'z')
                && senha.chars().anyMatch(c -> c >= '0' && c <= '9')
                && senha.chars().anyMatch(c -> simbolos.indexOf(c) >= 0);
    }

    AcessoChatwoot autenticarChatwoot(String email, String senha) {
        if (chatwoot.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, semEndereco().motivo());
        }
        var sessao = new Sessao(chatwoot);
        try {
            var resposta = sessao.enviarJson("/auth/sign_in", json.writeValueAsString(
                    Map.of("email", email, "password", senha)));
            if (resposta.statusCode() == 206) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "A verificação em duas etapas do Chatwoot ainda não está disponível neste guia.");
            }
            if (resposta.statusCode() == 401 || resposta.statusCode() == 403) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                        "O Chatwoot recusou o e-mail ou a senha informados.");
            }
            if (resposta.statusCode() != 200 || resposta.headers().firstValue("access-token").isEmpty()) {
                throw chatwootIndisponivel();
            }
            try {
                var usuario = json.readTree(resposta.body()).path("data");
                long id = usuario.path("id").longValue();
                var organizacoes = new ArrayList<OrganizacaoChatwoot>();
                for (var conta : usuario.path("accounts")) {
                    long contaId = conta.path("id").longValue();
                    if (contaId > 0 && "administrator".equals(conta.path("role").asText())
                            && "active".equals(conta.path("status").asText())) {
                        organizacoes.add(new OrganizacaoChatwoot(contaId, conta.path("name").asText()));
                    }
                }
                if (id <= 0 || organizacoes.isEmpty()) {
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                            "A conta precisa administrar uma organização ativa do Chatwoot.");
                }
                return new AcessoChatwoot(id, List.copyOf(organizacoes));
            } finally {
                sessao.encerrarChatwoot(resposta);
            }
        } catch (InterruptedException erro) {
            Thread.currentThread().interrupt();
            throw chatwootIndisponivel();
        } catch (IOException | IllegalArgumentException | tools.jackson.core.JacksonException erro) {
            throw chatwootIndisponivel();
        }
    }

    private static ResponseStatusException chatwootIndisponivel() {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                "O Chatwoot não respondeu como esperado. Tente novamente.");
    }

    record OrganizacaoChatwoot(long id, String nome) {}
    record AcessoChatwoot(long usuario, List<OrganizacaoChatwoot> organizacoes) {}

    private Resultado criarMathesar(ServicoInstalacao.Cadastro cadastro, String senha)
            throws IOException, InterruptedException {
        if (mathesar.isBlank()) return semEndereco();
        var sessao = new Sessao(mathesar);
        var formulario = sessao.formulario("/complete_installation/", "csrfmiddlewaretoken");
        if (formulario == null) {
            var login = sessao.formulario("/auth/login/", "csrfmiddlewaretoken");
            if (login == null) return jaConfigurado();
            sessao.enviar(login, Map.of("username", cadastro.usuarioLogin(), "password", senha));
            if (!sessao.temCookieComPrefixo("sessionid")) {
                return bloqueado("O Mathesar recusou o usuário ou a senha informados.");
            }
        } else {
            sessao.enviar(formulario, Map.of("username", cadastro.usuarioLogin(),
                    "password1", senha, "password2", senha));
            if (!sessao.temCookieComPrefixo("sessionid")) {
                return bloqueado("O Mathesar recusou a criação da conta. Abra o Mathesar para conferir os campos.");
            }
        }
        return globalDisponivelNoMathesar(sessao) ? pronto(cadastro.usuarioLogin())
                : bloqueado("O login do Mathesar foi confirmado, mas a GLOBAL ainda não abre pela conexão FIRMA.");
    }

    private boolean globalDisponivelNoMathesar(Sessao sessao) throws IOException, InterruptedException {
        long banco = localizarMathesar(
                chamarMathesar(sessao, "databases.configured.list", Map.of()), "name", "afirma_dev", "id");
        if (banco == 0) return false;
        long esquema = localizarMathesar(
                chamarMathesar(sessao, "schemas.list", Map.of("database_id", banco)), "name", "public", "oid");
        if (esquema == 0) return false;
        long tabela = localizarMathesar(
                chamarMathesar(sessao, "tables.list", Map.of("database_id", banco, "schema_oid", esquema)),
                "name", "GLOBAL", "oid");
        return tabela != 0 && chamarMathesar(sessao, "records.list",
                Map.of("database_id", banco, "table_oid", tabela, "limit", 1)).path("results").isArray();
    }

    private JsonNode chamarMathesar(Sessao sessao, String metodo, Map<String, Object> parametros)
            throws IOException, InterruptedException {
        String pedido = json.writeValueAsString(
                Map.of("jsonrpc", "2.0", "id", 1, "method", metodo, "params", parametros));
        var resposta = sessao.enviarRpcMathesar(pedido);
        return resposta.statusCode() == 200 ? json.readTree(resposta.body()).path("result") : json.missingNode();
    }

    private static long localizarMathesar(JsonNode itens, String campo, String valor, String chave) {
        for (var item : itens) {
            if (valor.equals(item.path(campo).asText())) return item.path(chave).asLong();
        }
        return 0;
    }

    private Resultado verificarMaily() throws IOException, InterruptedException {
        if (maily.isBlank()) return semEndereco();
        var sessao = new Sessao(maily);
        var resposta = sessao.consultar(URI.create(maily).resolve("/playground"), null);
        return resposta.statusCode() == 200 ? pronto("playground") : recusado();
    }

    Resultado verificarSms(String usuario, String senha) {
        if (sms.isBlank()) return semEndereco();
        var sessao = new Sessao(sms);
        String credenciais = Base64.getEncoder().encodeToString(
                (usuario + ":" + senha).getBytes(StandardCharsets.UTF_8));
        try {
            var resposta = sessao.consultar(URI.create(sms).resolve("devices"), "Basic " + credenciais);
            if (resposta.statusCode() == 401 || resposta.statusCode() == 403) {
                if ("sms".equalsIgnoreCase(usuario)) {
                    return bloqueado("Na aba HOME, ative Cloud server. Use o Username e o Password exibidos na seção Cloud Server.");
                }
                return bloqueado("Confira o Username e o Password exibidos em Cloud Server no SMS Gateway.");
            }
            if (resposta.statusCode() == 200) {
                var dispositivos = json.readTree(resposta.body());
                if (dispositivos.isArray()) {
                    return dispositivos.isEmpty() ? bloqueado("No Android, inicie o serviço e tente de novo.")
                            : pronto(usuario);
                }
            }
        } catch (InterruptedException erro) {
            Thread.currentThread().interrupt();
        } catch (IOException | IllegalArgumentException erro) {
            return bloqueado("O servidor SMS não respondeu. Verifique se ele está ligado.");
        }
        return bloqueado("Não foi possível consultar o Android no servidor SMS.");
    }

    static Resultado bloqueado(String motivo) {
        return new Resultado("BLOQUEADO", null, motivo);
    }

    private static Resultado pronto(String identificador) {
        return new Resultado("PRONTO", identificador, null);
    }

    private static Resultado recusado() {
        return bloqueado("O serviço recusou a criação ou o login. Confira os dados e tente novamente.");
    }

    private static Resultado jaConfigurado() {
        return bloqueado("Já existe uma conta. Abra o serviço e confira se ela usa os dados e a senha deste guia.");
    }

    private static Resultado semEndereco() {
        return bloqueado("O endereço de provisionamento deste serviço não está configurado.");
    }

    private static boolean redirecionouPara(HttpResponse<String> resposta, String destino) {
        return resposta.statusCode() >= 300 && resposta.statusCode() < 400
                && resposta.headers().firstValue("location").orElse("").endsWith(destino);
    }

    record Resultado(String estado, String identificador, String motivo, Long organizacao, Long usuario) {
        Resultado(String estado, String identificador, String motivo) {
            this(estado, identificador, motivo, null, null);
        }
    }

    private static final class Sessao {
        private final URI origem;
        private final CookieManager cookies = new CookieManager();
        private final HttpClient cliente = HttpClient.newBuilder().cookieHandler(cookies)
                .connectTimeout(Duration.ofSeconds(4)).build();

        private Sessao(String origem) {
            this.origem = URI.create(origem);
        }

        HttpResponse<String> consultar(URI uri, String autorizacao) throws IOException, InterruptedException {
            var consulta = pedido(uri);
            if (autorizacao != null) consulta.header("Authorization", autorizacao);
            return cliente.send(consulta.GET().build(), HttpResponse.BodyHandlers.ofString());
        }

        Formulario formulario(String caminho, String campo) throws IOException, InterruptedException {
            var resposta = cliente.send(pedido(origem.resolve(caminho)).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            if (resposta.statusCode() != 200) return null;
            var pagina = Jsoup.parse(resposta.body(), resposta.uri().toString());
            var formulario = pagina.select("form[method=post]").stream()
                    .filter(item -> item.hasAttr("action")
                            ? origem.resolve(caminho).equals(resposta.uri().resolve(item.attr("action")))
                            : resposta.uri().equals(origem.resolve(caminho)))
                    .filter(item -> item.selectFirst("input[name=" + campo + "]") != null)
                    .findFirst().orElse(null);
            if (formulario == null) return null;
            var dados = new LinkedHashMap<String, String>();
            formulario.select("input[type=hidden][name]").forEach(input -> dados.put(input.attr("name"), input.val()));
            return new Formulario(resposta.uri(), dados);
        }

        HttpResponse<String> enviar(Formulario formulario, Map<String, String> entrada)
                throws IOException, InterruptedException {
            var dados = new LinkedHashMap<>(formulario.campos());
            dados.putAll(entrada);
            var corpo = dados.entrySet().stream().map(item -> codificar(item.getKey()) + "=" + codificar(item.getValue()))
                    .collect(Collectors.joining("&"));
            var requisicao = pedido(formulario.endereco()).header("Content-Type", "application/x-www-form-urlencoded")
                    .header("Origin", origem.getScheme() + "://" + origem.getAuthority())
                    .header("Referer", formulario.endereco().toString());
            return cliente.send(requisicao.POST(HttpRequest.BodyPublishers.ofString(corpo)).build(),
                    HttpResponse.BodyHandlers.ofString());
        }

        HttpResponse<String> enviarJson(String caminho, String corpo) throws IOException, InterruptedException {
            return cliente.send(pedido(origem.resolve(caminho)).header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(corpo)).build(), HttpResponse.BodyHandlers.ofString());
        }

        String motivoCadastroChatwoot() throws IOException, InterruptedException {
            var pagina = consultar(origem.resolve("/installation/onboarding"), null);
            if (pagina.statusCode() != 200) {
                return "O Chatwoot não confirmou o login. Abra o serviço para conferir se a conta foi criada.";
            }
            var aviso = Jsoup.parse(pagina.body()).selectFirst("form .bg-red-500");
            String motivo = aviso == null ? "" : aviso.text().toLowerCase(java.util.Locale.ROOT);
            if (motivo.contains("password")) {
                return "O Chatwoot recusou a senha. Use maiúscula, minúscula, número e símbolo e confira o tamanho.";
            }
            if (motivo.contains("email") || motivo.contains("e-mail")) {
                return "O Chatwoot recusou o e-mail do cadastro. Confira o endereço no formulário inicial do serviço.";
            }
            return "O Chatwoot recusou o primeiro cadastro. Abra o formulário inicial do serviço para conferir os dados.";
        }

        HttpResponse<String> enviarRpcMathesar(String corpo) throws IOException, InterruptedException {
            var destino = origem.resolve("/api/rpc/v0/");
            var requisicao = pedido(destino).header("Content-Type", "application/json")
                    .header("Origin", origem.getScheme() + "://" + origem.getAuthority());
            cookies.getCookieStore().getCookies().stream().filter(cookie -> "csrftoken".equals(cookie.getName()))
                    .findFirst().ifPresent(cookie -> requisicao.header("X-CSRFToken", cookie.getValue()));
            return cliente.send(requisicao.POST(HttpRequest.BodyPublishers.ofString(corpo)).build(),
                    HttpResponse.BodyHandlers.ofString());
        }

        void encerrarChatwoot(HttpResponse<String> resposta) {
            var requisicao = pedido(origem.resolve("/auth/sign_out")).DELETE();
            for (String cabecalho : List.of("access-token", "client", "uid")) {
                var valor = resposta.headers().firstValue(cabecalho);
                if (valor.isEmpty()) return;
                requisicao.header(cabecalho, valor.get());
            }
            try {
                cliente.send(requisicao.build(), HttpResponse.BodyHandlers.discarding());
            } catch (InterruptedException erro) {
                Thread.currentThread().interrupt();
            } catch (IOException erro) {
                // O token temporário nunca é entregue ao navegador nem usado pela FIRMA.
            }
        }

        boolean temCookieComPrefixo(String prefixo) {
            return cookies.getCookieStore().getCookies().stream().map(HttpCookie::getName)
                    .anyMatch(nome -> nome.startsWith(prefixo));
        }

        boolean autenticado(HttpResponse<String> resposta, String login, String instalacao)
                throws IOException, InterruptedException {
            if (resposta.statusCode() < 300 || resposta.statusCode() >= 400) return false;
            var pagina = cliente.send(pedido(origem.resolve("/")).GET().build(), HttpResponse.BodyHandlers.ofString());
            var redirecionamento = pagina.headers().firstValue("location").orElse("");
            return pagina.statusCode() == 200 || (!redirecionamento.isBlank()
                    && !redirecionamento.contains(login) && !redirecionamento.contains(instalacao));
        }

        private static HttpRequest.Builder pedido(URI uri) {
            return HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(12));
        }

        private static String codificar(String texto) {
            return URLEncoder.encode(texto, StandardCharsets.UTF_8);
        }

        private record Formulario(URI endereco, Map<String, String> campos) {}
    }
}
