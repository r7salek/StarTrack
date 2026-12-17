package com.star_track.star_track.starTrack.registration.cambridge;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.star_track.star_track.starTrack.registration.controller.SessionController;
import com.star_track.star_track.starTrack.registration.security.oauth2.CustomOidcUserService;
import com.star_track.star_track.starTrack.registration.service.UserService;
import com.star_track.star_track.starTrack.resource.ReviewerResource;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

@WebMvcTest({SessionController.class, ReviewerResource.class})
@ContextConfiguration(classes = {CambridgeSecurity.class, SessionController.class, ReviewerResource.class,
        CustomOidcUserService.class, CambridgeSecurityTests.Support.class, CambridgeCallbackTests.Provider.class})
@TestPropertySource(properties = {
        "startrack.cambridge.enabled=true",
        "startrack.cambridge.origin=https://staging.startrack.test",
        "startrack.cambridge.tenant=11111111-1111-1111-1111-111111111111",
        "startrack.cambridge.client-id=33333333-3333-3333-3333-333333333333",
        "startrack.cambridge.client-secret=synthetic"})
class CambridgeCallbackTests {
    @Autowired MockMvc mvc;
    @Autowired Provider provider;
    @MockitoBean CambridgeAccounts accounts;
    @MockitoBean UserService legacyRegistration;

    @TestConfiguration(proxyBeanMethods = false)
    static class Provider {
        final Map<String, String> replies = new ConcurrentHashMap<>();

        @Bean(destroyMethod = "close")
        AutoCloseable stopProvider(HttpServer server) {
            return () -> server.stop(0);
        }

        @Bean
        HttpServer server() throws IOException {
            var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", exchange -> {
                try (exchange) {
                    exchange.getRequestBody().readAllBytes();
                    byte[] body = replies.get(exchange.getRequestURI().getPath()).getBytes(java.nio.charset.StandardCharsets.UTF_8);
                    exchange.getResponseHeaders().add("Content-Type", "application/json");
                    exchange.sendResponseHeaders(200, body.length);
                    exchange.getResponseBody().write(body);
                }
            });
            server.start();
            return server;
        }

        @Bean @Primary
        ClientRegistrationRepository localProvider(HttpServer server,
                @Qualifier("cambridgeClients") ClientRegistrationRepository clients) {
            String base = "http://127.0.0.1:" + server.getAddress().getPort();
            var registration = ClientRegistration.withClientRegistration(clients.findByRegistrationId("cambridge"))
                    .tokenUri(base + "/token").jwkSetUri(base + "/keys").build();
            return new InMemoryClientRegistrationRepository(registration);
        }
    }

    @Test void signedCallbackSkipsSocialRegistrationAndReachesCambridgeChecks() throws Exception {
        var start = mvc.perform(get("/oauth2/authorization/cambridge")).andReturn();
        var params = UriComponentsBuilder.fromUriString(start.getResponse().getRedirectedUrl())
                .build().getQueryParams();
        var key = new RSAKeyGenerator(2048).keyID("test").generate();
        var expires = Instant.now().plusSeconds(600);
        var claims = new JWTClaimsSet.Builder()
                .issuer("https://login.microsoftonline.com/11111111-1111-1111-1111-111111111111/v2.0")
                .audience("33333333-3333-3333-3333-333333333333").subject("synthetic")
                .issueTime(new Date()).expirationTime(Date.from(expires))
                .claim("nonce", params.getFirst("nonce")).build();
        var token = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("test").build(), claims);
        token.sign(new RSASSASigner(key));
        provider.replies.put("/keys", new JWKSet(key.toPublicJWK()).toString());
        provider.replies.put("/token", """
                {"access_token":"sample","token_type":"Bearer","expires_in":600,"id_token":"%s"}
                """.formatted(token.serialize()));
        var identity = new CambridgeAccounts.Identity(42, "synthetic", expires);
        when(accounts.signIn(any(OidcIdToken.class))).thenReturn(identity);
        var result = mvc.perform(get("/login/oauth2/code/cambridge")
                .session((MockHttpSession) start.getRequest().getSession())
                .param("state", java.net.URLDecoder.decode(params.getFirst("state"), java.nio.charset.StandardCharsets.UTF_8)).param("code", "sample"))
                .andExpect(redirectedUrl("/#/projects")).andReturn();
        assertEquals(identity, result.getRequest().getSession(false).getAttribute(CambridgeSecurity.IDENTITY));
        verify(accounts).signIn(any(OidcIdToken.class));
        verifyNoInteractions(legacyRegistration);
    }
}
