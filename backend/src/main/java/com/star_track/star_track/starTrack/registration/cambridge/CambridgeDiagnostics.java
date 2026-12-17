package com.star_track.star_track.starTrack.registration.cambridge;

import com.star_track.star_track.starTrack.exception.RequestIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.transaction.TransactionException;

final class CambridgeDiagnostics {
    private static final Logger LOG = LoggerFactory.getLogger(CambridgeDiagnostics.class);

    enum Stage { CALLBACK, ACCOUNT, SESSION }
    enum Reason {
        LOGIN_SESSION_MISSING, STATE_INVALID, PROVIDER_DENIED, CLIENT_REJECTED,
        TOKEN_EXCHANGE_FAILED, TOKEN_INVALID, NONCE_INVALID, OIDC_FAILURE,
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
                stage, classify(stage, error), RequestIdFilter.requestId(request));
    }

    static Reason classify(Stage stage, RuntimeException error) {
        if (error instanceof Denied denied) return denied.reason;
        if (error instanceof DataAccessException || error instanceof TransactionException)
            return Reason.DATABASE_FAILURE;
        if (stage != Stage.CALLBACK) return Reason.INTERNAL_FAILURE;
        if (!(error instanceof OAuth2AuthenticationException oauth)) return Reason.OIDC_FAILURE;
        // Error codes can be supplied by the remote endpoint. Only log our fixed categories.
        return switch (oauth.getError().getErrorCode()) {
            case "authorization_request_not_found" -> Reason.LOGIN_SESSION_MISSING;
            case "invalid_state_parameter" -> Reason.STATE_INVALID;
            case "access_denied" -> Reason.PROVIDER_DENIED;
            case "invalid_client" -> Reason.CLIENT_REJECTED;
            case "invalid_grant", "invalid_token_response" -> Reason.TOKEN_EXCHANGE_FAILED;
            case "invalid_id_token", "invalid_token", "missing_signature_verifier" -> Reason.TOKEN_INVALID;
            case "invalid_nonce" -> Reason.NONCE_INVALID;
            default -> Reason.OIDC_FAILURE;
        };
    }

    private CambridgeDiagnostics() {}
}
