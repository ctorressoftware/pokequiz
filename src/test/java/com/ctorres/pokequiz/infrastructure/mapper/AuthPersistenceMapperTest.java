package com.ctorres.pokequiz.infrastructure.mapper;

import com.ctorres.pokequiz.domain.model.auth.RefreshToken;
import com.ctorres.pokequiz.domain.model.auth.Role;
import com.ctorres.pokequiz.domain.model.auth.User;
import com.ctorres.pokequiz.infrastructure.persistence.entity.RefreshTokenEntity;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AuthPersistenceMapperTest {
    @Test
    void preservesUserCredentialsStatusAndRolesAcrossRoundTrip() {
        var user = User.restore(UUID.randomUUID(), "alice", "encoded-password", false,
                Set.of(new Role(UUID.randomUUID(), "USER", "Normal user", true),
                       new Role(UUID.randomUUID(), "ADMIN", "Administrator", false)));
        var mapper = new UserMapper();
        var entity = mapper.map(user);
        assertEquals(user.id(), entity.getId());
        assertEquals(user.passwordHash(), entity.getPasswordHash());
        assertFalse(entity.isActive());
        assertEquals(2, entity.getRoles().size());
        assertEquals(user, mapper.map(entity));
    }

    @Test
    void preservesRefreshTokenRotationAndAuditMetadata() {
        var issued = OffsetDateTime.parse("2026-01-01T10:00:00Z");
        var original = RefreshToken.create(UUID.randomUUID(), "token-hash", issued,
                issued.plusDays(15), "192.0.2.10", "test-agent");
        original.setRevokedAt(issued.plusHours(1));
        original.setReplacedByHash("replacement-hash");
        var mapper = new RefreshTokenMapper();
        var restored = mapper.map(mapper.map(original));
        assertEquals(original.getId(), restored.getId());
        assertEquals(original.getUserId(), restored.getUserId());
        assertEquals(original.getTokenHash(), restored.getTokenHash());
        assertEquals(original.getIssuedAt(), restored.getIssuedAt());
        assertEquals(original.getExpiresAt(), restored.getExpiresAt());
        assertEquals(original.getRevokedAt(), restored.getRevokedAt());
        assertEquals(original.getReplacedByHash(), restored.getReplacedByHash());
        assertEquals(original.getIp(), restored.getIp());
        assertEquals(original.getUserAgent(), restored.getUserAgent());
    }

    @Test
    void preservesNullRotationFieldsForNewRefreshToken() {
        var issued = OffsetDateTime.parse("2026-01-01T10:00:00Z");
        var original = RefreshToken.create(UUID.randomUUID(), "token-hash", issued,
                issued.plusDays(15), null, null);
        var mapper = new RefreshTokenMapper();
        var restored = mapper.map(mapper.map(original));
        assertNull(restored.getRevokedAt());
        assertNull(restored.getReplacedByHash());
        assertNull(restored.getIp());
        assertNull(restored.getUserAgent());
    }

    @Test
    void mapsNullRefreshTokenInBothDirections() {
        var mapper = new RefreshTokenMapper();
        assertNull(mapper.map((RefreshToken) null));
        assertNull(mapper.map((RefreshTokenEntity) null));
    }
}
