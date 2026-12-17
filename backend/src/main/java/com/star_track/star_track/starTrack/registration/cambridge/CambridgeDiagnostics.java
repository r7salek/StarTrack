package com.star_track.star_track.starTrack.registration.cambridge;

import com.star_track.star_track.starTrack.exception.RequestIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthorizationException;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.transaction.TransactionException;
import org.springframework.util.StringUtils;

import javax.net.ssl.SSLException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.net.http.HttpTimeoutException;
import java.security.cert.CertificateException;

final class CambridgeDiagnostics {
    private static final Logger LOG = LoggerFactory.getLogger(CambridgeDiagnostics.class);

    enum Stage { CALLBACK, ACCOUNT, SESSION }
    enum Reason {
        LOGIN_SESSION_MISSING, STATE_INVALID, PROVIDER_DENIED, CLIENT_REJECTED,
        TOKEN_EXCHANGE_FAILED, TOKEN_INVALID, NONCE_INVALID, OIDC_FAILURE,
        CALLBACK_PARAMS_MISSING, CALLBACK_STATE_MISSING, CALLBACK_RESULT_MISSING,
        PROVIDER_REQUEST_INVALID, TOKEN_REQUEST_INVALID, REGISTRATION_MISSING,
        PROVIDER_UNAVAILABLE, PROVIDER_INTERACTION_REQUIRED, PROVIDER_CONFIG_INVALID,
        PROVIDER_OTHER, TOKEN_RESPONSE_OTHER, USERINFO_INVALID, AUTH_SERVICE_FAILURE,
        TLS_FAILURE, DNS_FAILURE, CONNECTION_FAILED, NETWORK_TIMEOUT,
        TENANT_MISMATCH, GROUP_OVERAGE, GROUP_MISSING, GROUP_MALFORMED, GROUP_NOT_MATCHED,
        TOKEN_EXPIRED, IDENTITY_INVALID, CONTACT_MISSING, EMAIL_CONFLICT, ACCOUNT_DISABLED,
        ACCOUNT_DELETED, SESSION_EXPIRED, IDENTITY_MISMATCH, DATABASE_FAILURE, INTERNAL_FAILURE
    }

    static final class Denied extends AccessDeniedException {
        final Reason reason;

        Denied(Reason reason) {
            super("Cambridge access denied");
            this.reason = reason;
        }
    }

    // No exception, provider text, identity, request parameters or caller-supplied IDs.
    static void failure(HttpServletRequest request, Stage stage, RuntimeException error) {
        LOG.warn("CambridgeSSO stage={} reason={} requestId={}",
                stage, classify(request, stage, error), RequestIdFilter.requestId(request));
    }

    static Reason classify(HttpServletRequest request, Stage stage, RuntimeException error) {
        if (error instanceof Denied denied) return denied.reason;
        if (error instanceof DataAccessException || error instanceof TransactionException)
            return Reason.DATABASE_FAILURE;
        if (stage != Stage.CALLBACK) return Reason.INTERNAL_FAILURE;
        // Spring can wrap token endpoint and key retrieval failures several times.
        // Bound traversal and never use exception messages, class names or raw codes as output.
        Reason reason = Reason.AUTH_SERVICE_FAILURE;
        Throwable cause = error;
        for (int depth = 0; cause != null && depth < 12; depth++, cause = cause.getCause()) {
            if (cause instanceof SSLException || cause instanceof CertificateException) return Reason.TLS_FAILURE;
            if (cause instanceof UnknownHostException) return Reason.DNS_FAILURE;
            if (cause instanceof SocketTimeoutException || cause instanceof HttpTimeoutException)
                return Reason.NETWORK_TIMEOUT;
            if (cause instanceof ConnectException) return Reason.CONNECTION_FAILED;
            if (cause instanceof JwtException) reason = Reason.TOKEN_INVALID;
            if (cause instanceof OAuth2AuthenticationException oauth)
                reason = oauthReason(request, oauth.getError().getErrorCode());
            if (cause instanceof OAuth2AuthorizationException authorization)
                reason = oauthReason(request, authorization.getError().getErrorCode());
        }
        return reason;
    }

    private static Reason oauthReason(HttpServletRequest request, String code) {
        return switch (code) {
            case "invalid_request" -> invalidRequest(request);
            case "client_registration_not_found" -> Reason.REGISTRATION_MISSING;
            case "invalid_user_info_response" -> Reason.USERINFO_INVALID;
            case "server_error", "temporarily_unavailable" -> Reason.PROVIDER_UNAVAILABLE;
            case "interaction_required", "login_required", "consent_required", "account_selection_required" ->
                    Reason.PROVIDER_INTERACTION_REQUIRED;
            case "unauthorized_client", "invalid_scope", "unsupported_response_type", "unsupported_grant_type" ->
                    Reason.PROVIDER_CONFIG_INVALID;
            case "authorization_request_not_found" -> Reason.LOGIN_SESSION_MISSING;
            case "invalid_state_parameter" -> Reason.STATE_INVALID;
            case "access_denied" -> Reason.PROVIDER_DENIED;
            case "invalid_client" -> Reason.CLIENT_REJECTED;
            case "invalid_grant", "invalid_token_response" -> Reason.TOKEN_EXCHANGE_FAILED;
            case "invalid_id_token", "invalid_token", "missing_signature_verifier" -> Reason.TOKEN_INVALID;
            case "invalid_nonce" -> Reason.NONCE_INVALID;
            default -> {
                if (present(request, "error")) yield Reason.PROVIDER_OTHER;
                if (present(request, "code")) yield Reason.TOKEN_RESPONSE_OTHER;
                yield Reason.OIDC_FAILURE;
            }
        };
    }

    // Match Spring's callback parameter checks. Presence is diagnostic only.
    private static Reason invalidRequest(HttpServletRequest request) {
        boolean code = present(request, "code");
        boolean error = present(request, "error");
        if (!present(request, "state"))
            return code || error ? Reason.CALLBACK_STATE_MISSING : Reason.CALLBACK_PARAMS_MISSING;
        if (!code && !error) return Reason.CALLBACK_RESULT_MISSING;
        return code ? Reason.TOKEN_REQUEST_INVALID : Reason.PROVIDER_REQUEST_INVALID;
    }

    private static boolean present(HttpServletRequest request, String name) {
        return StringUtils.hasText(request.getParameter(name));
    }

    private CambridgeDiagnostics() {}
}
