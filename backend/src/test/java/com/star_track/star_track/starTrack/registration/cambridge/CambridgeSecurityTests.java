package com.star_track.star_track.starTrack.registration.cambridge;

import com.star_track.star_track.starTrack.exception.ApiErrorWriter;
import com.star_track.star_track.starTrack.model.User;
import com.star_track.star_track.starTrack.registration.controller.SessionController;
import com.star_track.star_track.starTrack.registration.dto.LocalUser;
import com.star_track.star_track.starTrack.resource.ReviewerResource;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.slf4j.LoggerFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({SessionController.class, ReviewerResource.class})
@ContextConfiguration(classes={CambridgeSecurity.class, SessionController.class, ReviewerResource.class,
        CambridgeSecurityTests.Support.class})
@TestPropertySource(properties={
    "startrack.cambridge.enabled=true",
    "startrack.cambridge.origin=https://staging.startrack.test",
    "startrack.cambridge.tenant=11111111-1111-1111-1111-111111111111",
    "startrack.cambridge.client-id=33333333-3333-3333-3333-333333333333",
    "startrack.cambridge.client-secret=synthetic"})
class CambridgeSecurityTests {
    @TestConfiguration
    @EnableWebSecurity
    @EnableMethodSecurity
    static class Support {
        @Bean ApiErrorWriter errors(ObjectMapper mapper) { return new ApiErrorWriter(mapper); }
    }

    @Autowired MockMvc mvc;
    @MockitoBean CambridgeAccounts accounts;

    @Test void loginUsesFixedCallbackPkceNonceAndState() throws Exception {
        mvc.perform(get("/oauth2/authorization/cambridge").header("Host","untrusted.test"))
            .andExpect(status().is3xxRedirection())
            .andExpect(header().string("Location", allOf(
                org.hamcrest.Matchers.startsWith("https://login.microsoftonline.com/11111111-1111-1111-1111-111111111111/oauth2/v2.0/authorize?"),
                containsString("state="), containsString("nonce="), containsString("code_challenge_method=S256"),
                containsString("staging.startrack.test"), not(containsString("untrusted.test")))));
        mvc.perform(get("/login/oauth2/code/cambridge?code=bad&state=unknown"))
            .andExpect(redirectedUrl("/#/login?error=access"));
        verifyNoInteractions(accounts);
    }

    @Test void incompleteCallbackKeepsGenericRedirectAndRedactsInputs() throws Exception {
        var logger = (Logger) LoggerFactory.getLogger(CambridgeDiagnostics.class);
        var events = new ListAppender<ILoggingEvent>();
        events.start();
        logger.addAppender(events);
        try {
            String url = "/login/oauth2/code/cambridge";
            for (var request : List.of(get(url), get(url).param("code", "sensitive-code"),
                    get(url).param("state", "sensitive-state"))) {
                mvc.perform(request).andExpect(redirectedUrl("/#/login?error=access"));
            }
            var reasons = List.of("CALLBACK_PARAMS_MISSING", "CALLBACK_STATE_MISSING", "CALLBACK_RESULT_MISSING");
            assertEquals(reasons.size(), events.list.size());
            for (int i = 0; i < reasons.size(); i++) {
                var event = events.list.get(i);
                assertTrue(event.getFormattedMessage().matches(
                        "CambridgeSSO stage=CALLBACK reason=" + reasons.get(i) + " requestId=[a-f0-9-]{36}"));
                assertNull(event.getThrowableProxy());
            }
            verifyNoInteractions(accounts);
        } finally {
            logger.detachAppender(events);
            events.stop();
        }
    }

    @Test void anonymousSessionHasNoIdentityAndLocalLoginCannotBeUsed() throws Exception {
        mvc.perform(get("/api/session")).andExpect(status().isOk())
            .andExpect(jsonPath("$.mode").value("cambridge")).andExpect(jsonPath("$.user").doesNotExist())
            .andExpect(jsonPath("$.csrfToken").isNotEmpty());
        mvc.perform(get("/api/reviewer/access").header("Authorization","Bearer synthetic"))
            .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/signin")).andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/signup")).andExpect(status().isForbidden());
    }

    @Test void permissionsRefreshAndDisabledUsersLoseSession() throws Exception {
        var session = new MockHttpSession();
        var identity = new CambridgeAccounts.Identity(42,"test",Instant.now().plusSeconds(60));
        session.setAttribute(CambridgeSecurity.IDENTITY,identity);
        when(accounts.current(identity)).thenReturn(user("ROLE_REVIEWER"),user("ROLE_USER"))
                .thenThrow(new AccessDeniedException("disabled"));
        mvc.perform(get("/api/reviewer/access").session(session)).andExpect(status().isNoContent());
        mvc.perform(get("/api/reviewer/access").session(session)).andExpect(status().isForbidden());
        mvc.perform(get("/api/reviewer/access").session(session)).andExpect(status().isUnauthorized());
        assertTrue(session.isInvalid());
    }

    @Test void logoutRequiresSessionCsrfToken() throws Exception {
        var session = new MockHttpSession();
        session.setAttribute(CambridgeSecurity.IDENTITY,new CambridgeAccounts.Identity(42,"test",Instant.now().plusSeconds(60)));
        when(accounts.current(any())).thenReturn(user("ROLE_USER"));
        var response = mvc.perform(get("/api/session").session(session)).andExpect(status().isOk())
            .andExpect(jsonPath("$.user.id").value("42")).andReturn().getResponse();
        String csrf = new ObjectMapper().readTree(response.getContentAsString()).get("csrfToken").asString();
        mvc.perform(post("/api/session/logout").session(session)).andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/signin").session(session).header("X-CSRF-TOKEN",csrf)).andExpect(status().isForbidden());
        mvc.perform(post("/api/session/logout").session(session).header("X-CSRF-TOKEN",csrf)).andExpect(status().isNoContent());
        assertTrue(session.isInvalid());
    }

    private LocalUser user(String role) {
        User user = new User();
        user.setId(42L);
        return new LocalUser("Test","Person","test@startrack.test","!",true,false,true,true,true,
                List.of(new SimpleGrantedAuthority(role)),user);
    }
}
