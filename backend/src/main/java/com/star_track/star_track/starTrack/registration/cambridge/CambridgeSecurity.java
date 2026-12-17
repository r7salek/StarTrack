package com.star_track.star_track.starTrack.registration.cambridge;

import com.star_track.star_track.starTrack.exception.ApiErrorWriter;
import com.star_track.star_track.starTrack.exception.RequestIdFilter;
import com.star_track.star_track.starTrack.registration.config.RestAuthenticationEntryPoint;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.registration.*;
import org.springframework.security.oauth2.client.web.*;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.context.NullSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.util.Assert;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.URI;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name="startrack.cambridge.enabled", havingValue="true")
public class CambridgeSecurity {
    static final String IDENTITY = CambridgeAccounts.Identity.class.getName();

    @Bean
    ClientRegistrationRepository cambridgeClients(
            @Value("${startrack.cambridge.tenant}") String tenant,
            @Value("${startrack.cambridge.client-id}") String client,
            @Value("${startrack.cambridge.client-secret}") String secret,
            @Value("${startrack.cambridge.origin}") String origin,
            @Value("${startrack.oauth.enabled:false}") boolean legacy) {
        URI site = URI.create(origin);
        Assert.isTrue(!legacy && site.getHost() != null && origin.equals("https://" + site.getHost()),
                "Cambridge requires a dedicated HTTPS origin and legacy OAuth disabled");
        Assert.hasText(secret, "Missing Cambridge client secret");
        String base = "https://login.microsoftonline.com/" + CambridgeAccounts.uuid(tenant);
        ClientRegistration registration = ClientRegistration.withRegistrationId("cambridge")
                .clientId(CambridgeAccounts.uuid(client)).clientSecret(secret)
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_POST)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .scope("openid", "profile", "email")
                .issuerUri(base + "/v2.0")
                .authorizationUri(base + "/oauth2/v2.0/authorize")
                .tokenUri(base + "/oauth2/v2.0/token")
                .jwkSetUri(base + "/discovery/v2.0/keys")
                .redirectUri(origin + "/backend/login/oauth2/code/cambridge")
                .clientName("University of Cambridge").build();
        return new InMemoryClientRegistrationRepository(registration);
    }

    @Bean
    SecurityFilterChain cambridgeChain(HttpSecurity http, ApiErrorWriter errors,
            ClientRegistrationRepository clients, CambridgeAccounts accounts) throws Exception {
        var resolver = new DefaultOAuth2AuthorizationRequestResolver(clients, "/oauth2/authorization");
        resolver.setAuthorizationRequestCustomizer(OAuth2AuthorizationRequestCustomizers.withPkce());
        // The servlet session stores the pending login, CSRF token and identity only.
        // Never reuse an OAuth principal or a cached role after the callback.
        http.securityContext(context -> context.securityContextRepository(new NullSecurityContextRepository()))
            .requestCache(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable)
            .httpBasic(AbstractHttpConfigurer::disable)
            .exceptionHandling(ex -> ex.authenticationEntryPoint(new RestAuthenticationEntryPoint(errors))
                    .accessDeniedHandler((req, res, e) -> errors.write(req, res, 403)))
            .authorizeHttpRequests(auth -> auth
                    .requestMatchers("/api/session", "/api/all", "/error",
                            "/oauth2/authorization/cambridge", "/login/oauth2/code/cambridge").permitAll()
                    .requestMatchers("/api/auth/**", "/sybeUser/passwordUpdate/**", "/oauth2/**").denyAll()
                    .anyRequest().authenticated())
            .oauth2Login(login -> login
                    // Prevent auto-discovery of the legacy social registration service.
                    .userInfoEndpoint(info -> info.oidcUserService(new OidcUserService()))
                    .loginPage("/oauth2/authorization/cambridge")
                    .authorizedClientRepository(new HttpSessionOAuth2AuthorizedClientRepository())
                    .authorizationEndpoint(endpoint -> endpoint.authorizationRequestResolver(resolver))
                    .successHandler((req, res, auth) -> {
                        try {
                            var identity = accounts.signIn(((OidcUser) auth.getPrincipal()).getIdToken());
                            clear(req);
                            req.getSession(true).setAttribute(IDENTITY, identity);
                            res.sendRedirect("/#/projects");
                        } catch (RuntimeException e) {
                            clear(req);
                            CambridgeDiagnostics.failure(req, CambridgeDiagnostics.Stage.ACCOUNT, e);
                            res.sendRedirect("/#/login?error=access");
                        }
                    })
                    .failureHandler((req, res, e) -> {
                        clear(req);
                        CambridgeDiagnostics.failure(req, CambridgeDiagnostics.Stage.CALLBACK, e);
                        res.sendRedirect("/#/login?error=access");
                    }))
            .logout(logout -> logout.logoutUrl("/api/session/logout")
                    .logoutSuccessHandler((req, res, auth) -> res.setStatus(204)))
            .addFilterBefore(new RequestIdFilter(), SecurityContextHolderFilter.class)
            .addFilterBefore(new SessionIdentityFilter(accounts), AnonymousAuthenticationFilter.class);
        return http.build();
    }

    private static void clear(HttpServletRequest request) {
        var session = request.getSession(false);
        if (session != null) session.invalidate();
        SecurityContextHolder.clearContext();
    }

    static final class SessionIdentityFilter extends OncePerRequestFilter {
        private final CambridgeAccounts accounts;

        SessionIdentityFilter(CambridgeAccounts accounts) { this.accounts = accounts; }

        @Override
        protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
                throws ServletException, IOException {
            var session = req.getSession(false);
            if (session != null && session.getAttribute(IDENTITY) instanceof CambridgeAccounts.Identity identity) {
                try {
                    var user = accounts.current(identity);
                    SecurityContextHolder.getContext().setAuthentication(
                            UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()));
                } catch (RuntimeException denied) {
                    clear(req);
                    CambridgeDiagnostics.failure(req, CambridgeDiagnostics.Stage.SESSION, denied);
                }
            }
            chain.doFilter(req, res);
        }
    }
}
