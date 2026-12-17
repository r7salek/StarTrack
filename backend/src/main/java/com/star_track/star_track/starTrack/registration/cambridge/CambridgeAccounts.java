package com.star_track.star_track.starTrack.registration.cambridge;

import com.star_track.star_track.starTrack.model.Role;
import com.star_track.star_track.starTrack.model.User;
import com.star_track.star_track.starTrack.registration.dto.LocalUser;
import com.star_track.star_track.starTrack.registration.service.LocalUserDetailService;
import com.star_track.star_track.starTrack.repo.RoleRepo;
import com.star_track.star_track.starTrack.repo.UserRepo;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
@ConditionalOnProperty(name="startrack.cambridge.enabled", havingValue="true")
public class CambridgeAccounts {
    record Identity(long id, String key, Instant expires) {}
    private final UserRepo users;
    private final RoleRepo roles;
    private final LocalUserDetailService details;
    private final String tenant;
    private final String groupId;

    CambridgeAccounts(UserRepo users, RoleRepo roles, LocalUserDetailService details,
            @Value("${startrack.cambridge.tenant}") String tenant,
            @Value("${startrack.cambridge.group-id}") String groupId) {
        this.users = users;
        this.roles = roles;
        this.details = details;
        this.tenant = uuid(tenant);
        this.groupId = uuid(groupId);
    }

    static String uuid(String value) {
        if (value == null || !UUID.fromString(value).toString().equalsIgnoreCase(value))
            throw new IllegalArgumentException("Expected a UUID");
        return value.toLowerCase(Locale.ROOT);
    }

    @Transactional
    public Identity signIn(OidcIdToken token) {
        // Spring validates the issuer, signature, audience and nonce before this step.
        var claims = token.getClaims();
        if (!tenant.equalsIgnoreCase(token.getClaimAsString("tid"))
                || !(claims.get("groups") instanceof List<?> groups)
                || groups.stream().anyMatch(value -> !(value instanceof String))
                || groups.stream().noneMatch(value -> groupId.equalsIgnoreCase((String) value))
                || claims.containsKey("hasgroups")
                || (claims.get("_claim_names") instanceof Map<?, ?> names && names.containsKey("groups"))
                || token.getExpiresAt() == null || !token.getExpiresAt().isAfter(Instant.now()))
            throw denied();
        // Never match accounts by display name, email or Entra role claims.
        String key = tenant + ":" + uuid(token.getClaimAsString("oid"));
        User user = users.findByProviderAndProviderUserId("cambridge", key);
        if (user == null) {
            String email = contactEmail(token);
            if (users.existsByEmailIgnoreCase(email)) throw denied();
            user = new User();
            user.setProvider("cambridge");
            user.setProviderUserId(key);
            user.setEmail(email);
            user.setFirstName(name(token, "given_name", email.split("@")[0]));
            user.setLastName(name(token, "family_name", ""));
            user.setPassword("!"); // No usable local password.
            user.setEnabled(true);
            user.setCreatedDate(new Date());
            user.setModifiedDate(user.getCreatedDate());
            Set<Role> assigned = new HashSet<>();
            assigned.add(Objects.requireNonNull(roles.findByName(Role.ROLE_USER)));
            user.setRoles(assigned);
            user = users.saveAndFlush(user);
        }
        if (!user.isEnabled() || user.isDelete()) throw denied();
        return new Identity(user.getId(), key, token.getExpiresAt());
    }

    LocalUser current(Identity identity) {
        if (!identity.expires().isAfter(Instant.now()) || !identity.key().startsWith(tenant + ":")) throw denied();
        LocalUser local = details.loadUserById(identity.id());
        User user = local.getUser();
        if (!"cambridge".equals(user.getProvider()) || !identity.key().equals(user.getProviderUserId())
                || !user.isEnabled() || user.isDelete()) throw denied();
        return local;
    }

    private static String contactEmail(OidcIdToken token) {
        for (String claim : List.of("email", "preferred_username")) {
            if (token.getClaims().get(claim) instanceof String address) {
                String email = address.trim().toLowerCase(Locale.ROOT);
                if (email.length() <= 255 && email.matches("[a-z0-9._+-]+@[a-z0-9.-]+[.][a-z]{2,}")) return email;
            }
        }
        throw denied();
    }

    private static String name(OidcIdToken token, String claim, String fallback) {
        String value = token.getClaimAsString(claim);
        return value == null || value.isBlank() || value.length() > 255 ? fallback : value;
    }

    private static AccessDeniedException denied() {
        return new AccessDeniedException("Cambridge access denied");
    }
}
