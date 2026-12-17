package com.star_track.star_track.starTrack.registration.cambridge;

import com.star_track.star_track.starTrack.model.Role;
import com.star_track.star_track.starTrack.model.User;
import com.star_track.star_track.starTrack.registration.cambridge.CambridgeDiagnostics.Reason;
import com.star_track.star_track.starTrack.registration.dto.LocalUser;
import com.star_track.star_track.starTrack.registration.service.LocalUserDetailService;
import com.star_track.star_track.starTrack.repo.RoleRepo;
import com.star_track.star_track.starTrack.repo.UserRepo;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;

import java.time.Instant;
import java.util.Map;
import java.util.List;
import java.util.HashMap;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CambridgeAccountsTests {
    static final String TENANT = "11111111-1111-1111-1111-111111111111";
    static final String PERSON = "22222222-2222-2222-2222-222222222222";
    static final String OTHER = "33333333-3333-3333-3333-333333333333";
    final UserRepo users = mock(UserRepo.class);
    final RoleRepo roles = mock(RoleRepo.class);
    final LocalUserDetailService details = mock(LocalUserDetailService.class);
    static final String GROUP = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
    final CambridgeAccounts accounts = new CambridgeAccounts(users, roles, details, TENANT, GROUP);

    private OidcIdToken token(String tenant, String person) {
        return token(Map.of("oid",person,"tid",tenant,"groups",List.of(OTHER,GROUP.toUpperCase()),
                "email","review@startrack.test","roles",List.of("ROLE_ADMIN")));
    }

    private OidcIdToken token(Map<String,Object> claims) {
        return new OidcIdToken("test", Instant.now(), Instant.now().plusSeconds(60), claims);
    }

    @Test void rejectsMissingWrongMalformedOrIncompleteGroupsBeforeUserLookup() {
        var claims = new HashMap<>(token(TENANT,PERSON).getClaims());
        claims.remove("groups");
        assertThrows(AccessDeniedException.class, () -> accounts.signIn(token(claims)));
        for (Object groups : List.of(List.of(), List.of(OTHER), GROUP, List.of("prefix"+GROUP), List.of(1,GROUP))) {
            claims.put("groups",groups);
            assertThrows(AccessDeniedException.class, () -> accounts.signIn(token(claims)));
        }
        claims.put("groups",List.of(GROUP));
        claims.put("_claim_names",Map.of("groups","src1"));
        assertThrows(AccessDeniedException.class, () -> accounts.signIn(token(claims)));
        claims.remove("_claim_names");
        claims.put("hasgroups",true);
        assertThrows(AccessDeniedException.class, () -> accounts.signIn(token(claims)));
        assertThrows(AccessDeniedException.class, () -> accounts.signIn(token(OTHER, PERSON)));
        verifyNoInteractions(users);
    }

    @Test void requiresValidGroupConfigurationAndAnAccountIdentifier() {
        for (String bad : List.of("", "all", GROUP+","+OTHER))
            assertThrows(IllegalArgumentException.class, () -> new CambridgeAccounts(users,roles,details,TENANT,bad));
        var claims = new HashMap<>(token(TENANT,PERSON).getClaims());
        claims.remove("oid");
        assertEquals(CambridgeDiagnostics.Reason.IDENTITY_INVALID,
                assertThrows(CambridgeDiagnostics.Denied.class, () -> accounts.signIn(token(claims))).reason);
        verifyNoInteractions(users);
    }

    @Test void requiresAContactForNewUsersAndChecksFallbackForConflicts() {
        var claims = new HashMap<>(token(TENANT,PERSON).getClaims());
        claims.remove("email");
        assertThrows(AccessDeniedException.class, () -> accounts.signIn(token(claims)));
        claims.put("preferred_username","Contact@startrack.test");
        when(users.existsByEmailIgnoreCase("contact@startrack.test")).thenReturn(true);
        assertThrows(AccessDeniedException.class, () -> accounts.signIn(token(claims)));
        verify(users).existsByEmailIgnoreCase("contact@startrack.test");
        verify(users,never()).saveAndFlush(any());
    }

    @Test void localEmailCollisionNeverLinksAnAccount() {
        when(users.existsByEmailIgnoreCase("review@startrack.test")).thenReturn(true);
        assertThrows(AccessDeniedException.class, () -> accounts.signIn(token(TENANT, PERSON)));
        verify(users,never()).saveAndFlush(any());
    }

    @Test void provisionsOnlyBasicRoleAndRevokesDuringSession() {
        when(roles.findByName(Role.ROLE_USER)).thenReturn(new Role(Role.ROLE_USER));
        User[] saved = new User[1];
        when(users.saveAndFlush(any(User.class))).thenAnswer(call -> {
            saved[0] = call.getArgument(0);
            saved[0].setId(42L);
            return saved[0];
        });
        var identity = accounts.signIn(token(TENANT, PERSON));
        User user = saved[0];
        assertEquals("review@startrack.test",user.getEmail());
        assertEquals(1,user.getRoles().size());
        assertEquals(Role.ROLE_USER,user.getRoles().iterator().next().getName());
        when(users.findByProviderAndProviderUserId("cambridge",identity.key())).thenReturn(user);
        var local = mock(LocalUser.class);
        when(local.getUser()).thenReturn(user);
        when(details.loadUserById(42L)).thenReturn(local);
        assertSame(local, accounts.current(identity));
        assertThrows(AccessDeniedException.class, () -> accounts.current(
                new CambridgeAccounts.Identity(42,identity.key(),Instant.EPOCH)));
        assertEquals(TENANT+":"+PERSON, identity.key());
        var claims = new HashMap<>(token(TENANT, PERSON).getClaims());
        claims.put("email","changed@startrack.test");
        assertEquals(42L,accounts.signIn(token(claims)).id());
        assertEquals("review@startrack.test",user.getEmail());
        claims.remove("groups");
        assertThrows(AccessDeniedException.class, () -> accounts.signIn(token(claims)));
        verify(users,times(1)).saveAndFlush(any());
        verify(roles, never()).findByName(Role.ROLE_ADMIN);
        user.setEnabled(false);
        assertThrows(AccessDeniedException.class, () -> accounts.current(identity));
        assertThrows(AccessDeniedException.class, () -> accounts.signIn(token(TENANT,PERSON)));
    }

    @Test void reportsGroupFailuresWithoutLookingUpTheUser() {
        var claims = new HashMap<>(token(TENANT,PERSON).getClaims());
        claims.remove("groups");
        assertFailure(Reason.GROUP_MISSING, claims);
        claims.put("groups", GROUP);
        assertFailure(Reason.GROUP_MALFORMED, claims);
        claims.put("groups", List.of(OTHER));
        assertFailure(Reason.GROUP_NOT_MATCHED, claims);
        claims.put("hasgroups", true);
        assertFailure(Reason.GROUP_OVERAGE, claims);
        claims.put("tid", OTHER);
        assertFailure(Reason.TENANT_MISMATCH, claims);
        verifyNoInteractions(users);
    }

    @Test void distinguishesUnavailableAndConflictingContacts() {
        var claims = new HashMap<>(token(TENANT,PERSON).getClaims());
        claims.remove("email");
        assertFailure(Reason.CONTACT_MISSING, claims);
        claims.put("preferred_username", "contact@startrack.test");
        when(users.existsByEmailIgnoreCase("contact@startrack.test")).thenReturn(true);
        assertFailure(Reason.EMAIL_CONFLICT, claims);
        verify(users, never()).saveAndFlush(any());
    }

    @Test void distinguishesDisabledAndDeletedAccounts() {
        User user = new User();
        when(users.findByProviderAndProviderUserId("cambridge", TENANT + ":" + PERSON)).thenReturn(user);
        var claims = token(TENANT, PERSON).getClaims();
        assertFailure(Reason.ACCOUNT_DISABLED, claims);
        user.setDelete(true);
        assertFailure(Reason.ACCOUNT_DELETED, claims);
        assertEquals(Reason.SESSION_EXPIRED, assertThrows(CambridgeDiagnostics.Denied.class,
                () -> accounts.current(new CambridgeAccounts.Identity(42, "test", Instant.EPOCH))).reason);
    }

    private void assertFailure(Reason reason, Map<String,Object> claims) {
        var failure = assertThrows(CambridgeDiagnostics.Denied.class, () -> accounts.signIn(token(claims)));
        assertEquals(reason, failure.reason);
        assertEquals("Cambridge access denied", failure.getMessage());
    }
}
