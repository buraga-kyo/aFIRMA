package com.afirma.assina;

import java.net.URI;
import java.util.Collection;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SegurancaApi {

  private static final String CHAVE_TESTE =
    "afirma-teste-local-2026-chave-api-exclusiva";
  private static final String SEGREDO_TESTE =
    "afirma-teste-local-2026-segredo-jwt-hs256-exclusivo";
  private static final String EMISSOR_TESTE =
    "http://127.0.0.1:8080/local-test";
  private static final String PUBLICO_TESTE = "afirma.local-test";

  @Bean
  SecurityFilterChain configurar(
    HttpSecurity segurancaHttp,
    @Value("${APP_API_KEY_SHA256:}") String resumoChaveApi,
    Environment ambiente, SessaoPasskey sessoes, ConfiguracaoPasskey.OrigemPasskey origemPasskey,
    IdentidadeAssineai identidades
  ) throws Exception {
    if (ambiente.matchesProfiles("local-test")) {
      try {
        byte[] resumo = java.security.MessageDigest.getInstance(
          "SHA-256"
        ).digest(CHAVE_TESTE.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        resumoChaveApi = java.util.HexFormat.of().formatHex(resumo);
      } catch (java.security.NoSuchAlgorithmException erro) {
        throw new IllegalStateException("SHA-256 indisponível", erro);
      }
    }
    segurancaHttp
      .headers(cabecalhos ->
        cabecalhos.frameOptions(frame -> frame.sameOrigin())
      )
      .csrf(csrf -> csrf.disable())
      .sessionManagement(sessao ->
        sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
      )
      .authorizeHttpRequests(regras ->
        regras
          .requestMatchers(
            HttpMethod.GET,
            "/",
            "/assinatura",
            "/afirma/trator",
            "/afirma/regras-de-negocio",
            "/assineai/trator",
            "/assineai/modelos-email",
            "/assineai/pagina-assinatura",
            "/assineai/inventor", "/assineai/inventor/configuracao",
            "/assinatura/documentos",
            "/preparar-assinaturas",
            "/convite/**",
            "/web-panels/**",
            "/empresa",
            "/passkey/cadastro",
            "/entrar",
            "/instalacao",
            "/api/passkey/sessao",
            "/firma",
            "/firma-chat/trator",
            "/chat",
            "/chat/canais",
            "/chat/gestao",
            "/advai",
            "/sistema",
            "/talkative/trator",
            "/institucional",
            "/guia-de-estilo.html",
            "/css/**",
            "/js/**",
            "/fonts/**"
          )
          .permitAll()
          .requestMatchers(HttpMethod.POST, "/api/passkey/cadastro/opcoes", "/api/passkey/cadastro",
              "/api/passkey/login/opcoes", "/api/passkey/login", "/api/passkey/sair",
              "/api/passkey/cadastro/convite").permitAll()
          .requestMatchers(HttpMethod.POST, "/api/instalacao", "/api/instalacao/estado", "/api/instalacao/reiniciar",
                  "/api/instalacao/passkey", "/api/instalacao/passkey/opcoes", "/api/instalacao/chatwoot", "/api/instalacao/chatwoot/reiniciar", "/api/instalacao/whatsapp", "/api/instalacao/sms").permitAll()
          .requestMatchers("/api/convites/**")
          .permitAll()
          .requestMatchers(HttpMethod.GET, "/api/assinaturas/politica")
          .permitAll()
          .requestMatchers("/api/advai/**")
          .hasAuthority("SCOPE_pdf.sign")
          .requestMatchers("/api/envelopes/**")
          .hasAuthority("SCOPE_pdf.sign")
          .requestMatchers("/api/regras-negocio", "/api/regras-negocio/**")
          .hasAuthority("SCOPE_pdf.sign")
          .requestMatchers(HttpMethod.POST, "/api/envelopes")
          .hasAuthority("SCOPE_pdf.sign")
          .requestMatchers(HttpMethod.POST, "/api/blockchain/**")
          .permitAll()
          .requestMatchers(HttpMethod.POST, "/api/chat/interno/eventos")
          .permitAll()
          .requestMatchers(HttpMethod.POST, "/api/chat/interno/chatwoot")
          .permitAll()
          .requestMatchers("/api/canais/oficiais/webhook")
          .permitAll()
          .requestMatchers("/api/canais/oficiais/**")
          .hasAuthority("SCOPE_chat.manage")
          .requestMatchers("/api/integracoes/v1/**")
          .permitAll()
          .requestMatchers("/api/chat/admin/**")
          .hasAuthority("SCOPE_chat.manage")
          .requestMatchers("/api/relacionamento/**")
          .hasAuthority("SCOPE_chat.manage")
          .requestMatchers("/api/chat/**")
          .hasAnyAuthority("SCOPE_chat.use", "SCOPE_chat.manage")
          .requestMatchers(HttpMethod.POST, "/api/pdfs/**")
          .hasAuthority("SCOPE_pdf.sign")
          .anyRequest()
          .denyAll()
      )
      .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()))
      .addFilterBefore(new FiltroSessaoPasskey(sessoes, origemPasskey, identidades),
          BearerTokenAuthenticationFilter.class)
      .addFilterAfter(
        new FiltroChaveApi(resumoChaveApi),
        BearerTokenAuthenticationFilter.class
      );
    return segurancaHttp.build();
  }

  @Bean
  @Profile("!local-test")
  JwtDecoder decodificadorJwt(
    @Value("${APP_JWT_ISSUER_URI}") String emissor,
    @Value("${APP_JWT_AUDIENCE}") String audiencia
  ) {
    if (
      !"https".equalsIgnoreCase(URI.create(emissor).getScheme()) ||
      audiencia.isBlank()
    ) {
      throw new IllegalArgumentException(
        "Emissor JWT deve usar HTTPS e público não pode ser vazio"
      );
    }
    NimbusJwtDecoder decodificador = NimbusJwtDecoder.withIssuerLocation(
      emissor
    ).build();
    JwtClaimValidator<Collection<String>> validarPublico =
      new JwtClaimValidator<>(
        JwtClaimNames.AUD,
        publicos -> publicos != null && publicos.contains(audiencia)
      );
    decodificador.setJwtValidator(
      new DelegatingOAuth2TokenValidator<Jwt>(
        JwtValidators.createDefaultWithIssuer(emissor),
        validarPublico
      )
    );
    return decodificador;
  }

  @Bean
  @Profile("local-test")
  JwtDecoder decodificadorJwtLocal(ConfiguracaoAcessoCompartilhado configuracao) {
    NimbusJwtDecoder decodificador = NimbusJwtDecoder.withSecretKey(
      new SecretKeySpec(
        SEGREDO_TESTE.getBytes(java.nio.charset.StandardCharsets.UTF_8),
        "HmacSHA256"
      )
    )
      .macAlgorithm(MacAlgorithm.HS256)
      .build();
    JwtClaimValidator<Collection<String>> validarPublico =
      new JwtClaimValidator<>(
        JwtClaimNames.AUD,
        publicos -> publicos != null && publicos.contains(PUBLICO_TESTE)
      );
    org.springframework.security.oauth2.core.OAuth2TokenValidator<Jwt> validarPrazo = token -> {
      var emitidoEm = token.getIssuedAt();
      var expiraEm = token.getExpiresAt();
      var agora = java.time.Instant.now();
      if (emitidoEm != null && expiraEm != null && !emitidoEm.isAfter(agora.plusSeconds(30))
          && expiraEm.isAfter(agora)
          && !expiraEm.isAfter(emitidoEm.plusSeconds(configuracao.duracaoMinutos() * 60L))) {
        return org.springframework.security.oauth2.core.OAuth2TokenValidatorResult.success();
      }
      return org.springframework.security.oauth2.core.OAuth2TokenValidatorResult.failure(
          new org.springframework.security.oauth2.core.OAuth2Error("invalid_token", "Acesso local expirado. Reconecte no trator.", null));
    };
    decodificador.setJwtValidator(
      new DelegatingOAuth2TokenValidator<Jwt>(
        JwtValidators.createDefaultWithIssuer(EMISSOR_TESTE),
        validarPublico, validarPrazo
      )
    );
    return decodificador;
  }
}
