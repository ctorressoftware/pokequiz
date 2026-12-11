package com.ctorres.pokequiz.application.usecase.auth;

import com.ctorres.pokequiz.application.port.in.auth.login.LoginCommand;
import com.ctorres.pokequiz.application.port.in.auth.logout.LogoutCommand;
import com.ctorres.pokequiz.application.port.in.auth.refresh.RefreshCommand;
import com.ctorres.pokequiz.application.port.in.auth.register.RegisterCommand;
import com.ctorres.pokequiz.application.port.out.*;
import com.ctorres.pokequiz.application.usecase.auth.exception.*;
import com.ctorres.pokequiz.domain.model.auth.Role;
import com.ctorres.pokequiz.domain.model.auth.User;
import org.junit.jupiter.api.Test;
import java.time.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class AuthenticationOrchestratorTest {
    private final Clock clock = Clock.fixed(Instant.parse("2026-01-01T12:00:00Z"), ZoneOffset.UTC);
    private final UserRepository users = mock(UserRepository.class);
    private final RoleRepository roles = mock(RoleRepository.class);
    private final RefreshTokenRepository tokens = mock(RefreshTokenRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final TokenIssuer access = mock(TokenIssuer.class);
    private final RefreshTokenIssuer refresh = mock(RefreshTokenIssuer.class);
    private final Authenticator authenticator = mock(Authenticator.class);
    private final MetricManager metricManager = mock(MetricManager.class);
    private final AuthenticationOrchestrator orchestrator = new AuthenticationOrchestrator(
            users, roles, tokens, encoder, access, refresh, clock, authenticator, metricManager);
    private final User user = User.create("alice", "encoded");
    private final Role role = new Role(UUID.randomUUID(), "USER", "Normal user", true);

    @Test
    void rejectsWeakPasswordBeforeWriting() {
        assertThrows(WeakPasswordException.class, () -> orchestrator.register(new RegisterCommand("alice", "weak", "ip", "agent")));
        verifyNoInteractions(users, roles, tokens, encoder, access, refresh);
    }

    @Test
    void registersWithEncodedPasswordAndUserRole() {
        when(encoder.encode("Strong123!")).thenReturn("encoded");
        when(roles.findByName("USER")).thenReturn(Optional.of(role));
        when(access.issueAccessToken(any(), eq("alice"), eq(List.of("ROLE_USER")))).thenReturn("access");
        when(refresh.issueRefreshToken(any(User.class), eq("ip"), eq("agent"))).thenReturn(new RefreshToken("hash", "refresh"));
        var result = orchestrator.register(new RegisterCommand("alice", "Strong123!", "ip", "agent"));
        assertEquals("access", result.accessToken());
        assertEquals("refresh", result.refreshToken());
        verify(users).save(argThat(u -> u.username().equals("alice") && u.passwordHash().equals("encoded") && u.roles().contains(role)));
    }

    @Test
    void loginIssuesRefreshTokenForAuthenticatedUser() {
        when(authenticator.authenticate("alice", "secret")).thenReturn(new AccessToken("access"));
        when(users.getByUsername("alice")).thenReturn(user);
        when(refresh.issueRefreshToken(user, "ip", "agent")).thenReturn(new RefreshToken("hash", "refresh"));
        var result = orchestrator.login(new LoginCommand("alice", "secret", "ip", "agent"));
        assertEquals("access", result.accessToken());
        assertEquals("refresh", result.refreshToken());
        var order = inOrder(authenticator, users, refresh);
        order.verify(authenticator).authenticate("alice", "secret");
        order.verify(users).getByUsername("alice");
        order.verify(refresh).issueRefreshToken(user, "ip", "agent");
    }

    @Test
    void authenticationFailureDoesNotIssueToken() {
        var failure = new IllegalArgumentException("credentials rejected");
        when(authenticator.authenticate("alice", "wrong")).thenThrow(failure);
        assertSame(failure, assertThrows(IllegalArgumentException.class,
                () -> orchestrator.login(new LoginCommand("alice", "wrong", "ip", "agent"))));
        verifyNoInteractions(users, refresh, tokens, access);
    }

    @Test
    void rejectsInvalidRefreshToken() {
        when(tokens.findByTokenHashAndRevokedAtIsNullAndExpiresAtAfter(hash("old"), now())).thenReturn(Optional.empty());
        assertThrows(InvalidRefreshTokenException.class, () -> orchestrator.refresh(new RefreshCommand("old", "ip", "agent")));
        verifyNoInteractions(users, refresh, access);
    }

    @Test
    void rejectsInactiveUserDuringRefresh() {
        var old = oldToken();
        when(tokens.findByTokenHashAndRevokedAtIsNullAndExpiresAtAfter(hash("old"), now())).thenReturn(Optional.of(old));
        when(users.getById(user.id())).thenReturn(User.restore(user.id(), user.username(), user.passwordHash(), false, Set.of()));
        assertThrows(InactiveUserException.class, () -> orchestrator.refresh(new RefreshCommand("old", "ip", "agent")));
        verifyNoInteractions(access, refresh);
        verify(tokens, never()).save(any());
    }

    @Test
    void rotatesRefreshTokenAndPersistsRevocation() {
        user.roles().add(role);
        var old = oldToken();
        when(tokens.findByTokenHashAndRevokedAtIsNullAndExpiresAtAfter(hash("old"), now())).thenReturn(Optional.of(old));
        when(users.getById(user.id())).thenReturn(user);
        when(access.issueAccessToken(user.id(), user.username(), List.of("ROLE_USER"))).thenReturn("access");
        when(refresh.issueRefreshToken(user, "ip", "agent")).thenReturn(new RefreshToken("new-hash", "new-value"));
        var result = orchestrator.refresh(new RefreshCommand("old", "ip", "agent"));
        assertEquals("access", result.accessToken());
        assertEquals("new-value", result.refreshToken());
        assertEquals(now(), old.getRevokedAt());
        assertEquals("new-hash", old.getReplacedByHash());
        verify(tokens).save(old);
    }

    @Test
    void logoutRevokesByHashNotRawToken() {
        when(tokens.revokeByHash(hash("old"))).thenReturn(1);
        assertTrue(orchestrator.logout(new LogoutCommand("old")).revoked());
        verify(tokens).revokeByHash(hash("old"));
    }

    @Test
    void logoutReturnsFalseWhenNothingRevoked() {
        when(tokens.revokeByHash(hash("old"))).thenReturn(0);
        assertFalse(orchestrator.logout(new LogoutCommand("old")).revoked());
    }

    private OffsetDateTime now() { return OffsetDateTime.now(clock); }
    private com.ctorres.pokequiz.domain.model.auth.RefreshToken oldToken() {
        return com.ctorres.pokequiz.domain.model.auth.RefreshToken.create(user.id(), hash("old"), now().minusDays(1), now().plusDays(1), "ip", "agent");
    }
    private static String hash(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (Exception e) { throw new AssertionError(e); }
    }
}
