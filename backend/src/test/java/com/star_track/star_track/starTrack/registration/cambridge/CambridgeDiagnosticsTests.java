package com.star_track.star_track.starTrack.registration.cambridge;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.star_track.star_track.starTrack.exception.RequestIdFilter;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2AuthorizationException;

import static com.star_track.star_track.starTrack.registration.cambridge.CambridgeDiagnostics.*;
import static org.junit.jupiter.api.Assertions.*;

class CambridgeDiagnosticsTests {
    @Test void neverLogsUntrustedInputOrThrowable() {
        var log = (Logger) LoggerFactory.getLogger(CambridgeDiagnostics.class);
        var events = new ListAppender<ILoggingEvent>();
        events.start();
        log.addAppender(events);
        try {
            var request = new MockHttpServletRequest();
            String unsafe = "fake@example.test code=sample\r\nspoof";
            request.addHeader(RequestIdFilter.HEADER, "external");
            request.setQueryString("code=sample");
            request.addHeader("Authorization", "Bearer sample");
            failure(request, Stage.CALLBACK, new OAuth2AuthenticationException(new OAuth2Error(unsafe, unsafe, null)));
            failure(request, Stage.ACCOUNT, new DataIntegrityViolationException(unsafe));
            failure(request, Stage.SESSION, new RuntimeException(unsafe));
            String id = RequestIdFilter.requestId(request);
            assertTrue(id.matches("[a-f0-9-]{36}"));
            assertEquals(3, events.list.size());
            for (var event : events.list) assertNull(event.getThrowableProxy());
            assertEquals("CambridgeSSO stage=CALLBACK reason=OIDC_FAILURE requestId=" + id, events.list.get(0).getFormattedMessage());
            assertEquals("CambridgeSSO stage=ACCOUNT reason=DATABASE_FAILURE requestId=" + id, events.list.get(1).getFormattedMessage());
            assertEquals("CambridgeSSO stage=SESSION reason=INTERNAL_FAILURE requestId=" + id, events.list.get(2).getFormattedMessage());
        } finally {
            log.detachAppender(events);
            events.stop();
        }
    }

    @Test void distinguishesCallbackFailures() {
        assertEquals(Reason.LOGIN_SESSION_MISSING, callback("authorization_request_not_found"));
        assertEquals(Reason.STATE_INVALID, callback("invalid_state_parameter"));
        assertEquals(Reason.CLIENT_REJECTED, callback("invalid_client"));
        assertEquals(Reason.TOKEN_EXCHANGE_FAILED, callback("invalid_grant"));
        assertEquals(Reason.TOKEN_INVALID, callback("invalid_id_token"));
        assertEquals(Reason.NONCE_INVALID, callback("invalid_nonce"));
        assertEquals(Reason.PROVIDER_DENIED, callback("access_denied"));
    }

    @Test void distinguishesInvalidRequestAtEachBoundary() {
        var request = new MockHttpServletRequest();
        var error = new OAuth2AuthenticationException(new OAuth2Error("invalid_request"));
        assertEquals(Reason.CALLBACK_PARAMS_MISSING, classify(request, Stage.CALLBACK, error));
        request.setParameter("code", "sample");
        assertEquals(Reason.CALLBACK_STATE_MISSING, classify(request, Stage.CALLBACK, error));
        request.setParameter("state", "sample");
        assertEquals(Reason.TOKEN_REQUEST_INVALID, classify(request, Stage.CALLBACK, error));
        request.setParameter("code", " ");
        assertEquals(Reason.CALLBACK_RESULT_MISSING, classify(request, Stage.CALLBACK, error));
        request.setParameter("error", "invalid_request");
        assertEquals(Reason.PROVIDER_REQUEST_INVALID, classify(request, Stage.CALLBACK, error));
    }

    @Test void classifiesWrappedFailuresWithoutUsingMessages() {
        assertEquals(Reason.TLS_FAILURE, wrapped(new javax.net.ssl.SSLHandshakeException("sample")));
        assertEquals(Reason.DNS_FAILURE, wrapped(new java.net.UnknownHostException("sample")));
        assertEquals(Reason.CONNECTION_FAILED, wrapped(new java.net.ConnectException("sample")));
        assertEquals(Reason.NETWORK_TIMEOUT, wrapped(new java.net.http.HttpTimeoutException("sample")));
        assertEquals(Reason.CLIENT_REJECTED, wrapped(new OAuth2AuthorizationException(new OAuth2Error("invalid_client"))));
        assertEquals(Reason.AUTH_SERVICE_FAILURE, wrapped(new IllegalStateException("secret")));
        assertEquals(Reason.PROVIDER_INTERACTION_REQUIRED, callback("consent_required"));
        assertEquals(Reason.PROVIDER_CONFIG_INVALID, callback("invalid_scope"));
        assertEquals(Reason.PROVIDER_UNAVAILABLE, callback("server_error"));
    }

    private Reason wrapped(Exception cause) {
        return classify(new MockHttpServletRequest(), Stage.CALLBACK, new RuntimeException(cause));
    }

    private Reason callback(String code) {
        return classify(new MockHttpServletRequest(), Stage.CALLBACK, new OAuth2AuthenticationException(new OAuth2Error(code)));
    }
}
