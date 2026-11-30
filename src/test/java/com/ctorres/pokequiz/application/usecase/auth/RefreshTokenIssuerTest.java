package com.ctorres.pokequiz.application.usecase.auth;

import com.ctorres.pokequiz.application.port.out.RefreshTokenRepository;
import com.ctorres.pokequiz.domain.model.auth.User;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import java.time.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RefreshTokenIssuerTest {
    private final Clock clock = Clock.fixed(Instant.parse("2026-01-01T12:00:00.123Z"), ZoneOffset.UTC);
    private final RefreshTokenRepository repository = mock(RefreshTokenRepository.class);
    private final RefreshTokenIssuer issuer = new RefreshTokenIssuer(clock, repository);
    private final User user = User.create("alice", "hash");

    @Test
    void storesOnlyHashAndSetsExpiryAndMetadata() throws Exception {
        var result = issuer.issueRefreshToken(user, "ip", "agent");
        var captor = ArgumentCaptor.forClass(com.ctorres.pokequiz.domain.model.auth.RefreshToken.class);
        verify(repository).save(captor.capture());
        var saved = captor.getValue();
        String expectedHash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(result.value().getBytes(StandardCharsets.UTF_8)));
        assertEquals(expectedHash, saved.getTokenHash());
        assertEquals(expectedHash, result.hash());
        assertNotEquals(result.value(), saved.getTokenHash());
        assertEquals(user.id(), saved.getUserId());
        assertEquals(OffsetDateTime.parse("2026-01-01T12:00:00Z"), saved.getIssuedAt());
        assertEquals(saved.getIssuedAt().plusDays(15), saved.getExpiresAt());
        assertEquals("ip", saved.getIp());
        assertEquals("agent", saved.getUserAgent());
        assertNull(saved.getRevokedAt());
        assertNull(saved.getReplacedByHash());
    }

    @Test
    void createsDistinctTokensForSameUserAndTime() {
        var first = issuer.issueRefreshToken(user, "ip", "agent");
        var second = issuer.issueRefreshToken(user, "ip", "agent");
        assertNotEquals(first.value(), second.value());
        assertNotEquals(first.hash(), second.hash());
        verify(repository, times(2)).save(any());
    }
}
