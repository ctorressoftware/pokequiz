package com.ctorres.pokequiz.application.usecase.user;

import com.ctorres.pokequiz.application.port.in.user.register.RegisterCommand;
import com.ctorres.pokequiz.application.port.out.*;
import com.ctorres.pokequiz.application.usecase.auth.RefreshToken;
import com.ctorres.pokequiz.application.usecase.auth.RefreshTokenIssuer;
import com.ctorres.pokequiz.application.usecase.auth.exception.WeakPasswordException;
import com.ctorres.pokequiz.domain.model.auth.Role;
import com.ctorres.pokequiz.domain.model.auth.User;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class UserServiceTest {
    private final UserRepository users = mock(UserRepository.class);
    private final RoleRepository roles = mock(RoleRepository.class);
    private final RefreshTokenRepository tokens = mock(RefreshTokenRepository.class);
    private final TokenIssuer access = mock(TokenIssuer.class);
    private final RefreshTokenIssuer refresh = mock(RefreshTokenIssuer.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final MetricManager metricManager = mock(MetricManager.class);
    private final LogManager log = mock(LogManager.class);
    private final UserService userService = new UserService(users, roles, encoder, access, refresh, metricManager, log);
    private final Role role = new Role(UUID.randomUUID(), "USER", "Normal user", true);

    @Test
    void rejectsWeakPasswordBeforeWriting() {
        assertThrows(WeakPasswordException.class, () -> userService.register(new RegisterCommand(
                "alice",
                "weak",
                "ip",
                "agent"
        )));

        verifyNoInteractions(users, roles, tokens, encoder, access, refresh);
    }

    @Test
    void registersWithEncodedPasswordAndUserRole() {
        when(encoder.encode("Strong123!"))
                .thenReturn("encoded");

        when(roles.findByName("USER"))
                .thenReturn(Optional.of(role));

        when(access.issueAccessToken(any(), eq("alice"), eq(List.of("ROLE_USER"))))
                .thenReturn("access");

        when(refresh.issueRefreshToken(any(User.class), eq("ip"), eq("agent")))
                .thenReturn(new RefreshToken("hash", "refresh"));

        var result = userService.register(new RegisterCommand(
                "alice",
                "Strong123!",
                "ip",
                "agent")
        );

        assertEquals("access", result.accessToken());
        assertEquals("refresh", result.refreshToken());
        verify(users).save(argThat(u -> u.username().equals("alice")
                && u.passwordHash().equals("encoded")
                && u.roles().contains(role)
        ));
    }
}
