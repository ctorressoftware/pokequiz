package com.ctorres.pokequiz.application.usecase.auth;

import com.ctorres.pokequiz.application.port.in.auth.login.LoginCommand;
import com.ctorres.pokequiz.application.port.in.auth.login.LoginResult;
import com.ctorres.pokequiz.application.port.in.auth.login.LoginUseCase;
import com.ctorres.pokequiz.application.port.in.auth.logout.LogoutCommand;
import com.ctorres.pokequiz.application.port.in.auth.logout.LogoutResult;
import com.ctorres.pokequiz.application.port.in.auth.logout.LogoutUseCase;
import com.ctorres.pokequiz.application.port.in.auth.refresh.RefreshCommand;
import com.ctorres.pokequiz.application.port.in.auth.refresh.RefreshResult;
import com.ctorres.pokequiz.application.port.in.auth.refresh.RefreshUseCase;
import com.ctorres.pokequiz.application.port.out.*;
import com.ctorres.pokequiz.domain.model.auth.User;
import com.ctorres.pokequiz.application.usecase.auth.exception.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.stream.Collectors;

@Service
public class AuthenticationOrchestrator
        implements LoginUseCase, RefreshUseCase, LogoutUseCase {
    private final Authenticator authenticationService;
    private final Clock clock;
    private final TokenIssuer tokenIssuer;
    private final RefreshTokenIssuer refreshTokenIssuer;
    private final RefreshTokenRepository refreshTokenRepository;
    private final UserRepository userRepository;
    private final LogManager log;

    public AuthenticationOrchestrator(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            TokenIssuer tokenIssuer,
            RefreshTokenIssuer refreshTokenIssuer,
            Clock clock,
            Authenticator authenticationService,
            LogManager log
    ) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.tokenIssuer = tokenIssuer;
        this.refreshTokenIssuer = refreshTokenIssuer;
        this.clock = clock;
        this.authenticationService = authenticationService;
        this.log = log;
    }

    @Transactional
    public LoginResult login(LoginCommand command) {
        AccessToken accessToken = authenticationService
                .authenticate(command.username(), command.rawPassword());
        User user = userRepository.getByUsername(command.username());
        var refreshToken = refreshTokenIssuer.issueRefreshToken(user, command.ip(), command.userAgent());
        log.info("Login session staged: userId={}; awaiting commit", user.id());
        return LoginResult.of(accessToken.value(), refreshToken.value());
    }

    @Transactional
    public RefreshResult refresh(RefreshCommand command) {
        var hash = sha256Hex(command.refreshTokenValue());
        OffsetDateTime now = OffsetDateTime.now(clock);
        com.ctorres.pokequiz.domain.model.auth.RefreshToken found = refreshTokenRepository
                .findByTokenHashAndRevokedAtIsNullAndExpiresAtAfter(hash, now)
                .orElseThrow(InvalidRefreshTokenException::new);
        found.setRevokedAt(now);
        User user = userRepository.getById(found.getUserId());
        if (!user.active()) throw new InactiveUserException();
        var accessToken = tokenIssuer.issueAccessToken(user.id(), user.username(), user.roles().stream()
                .map(role -> "ROLE_" + role.name())
                .collect(Collectors.toList()));
        RefreshToken refreshToken = refreshTokenIssuer
                .issueRefreshToken(user, command.ip(), command.userAgent());
        found.setReplacedByHash(refreshToken.hash());
        refreshTokenRepository.save(found);
        log.debug("Session rotation staged: userId={}; awaiting commit", user.id());
        return RefreshResult.of(accessToken, refreshToken.value());
    }

    @Transactional
    public LogoutResult logout(LogoutCommand command) {
        var hash = sha256Hex(command.refreshTokenValue());
        boolean revoked = refreshTokenRepository.revokeByHash(hash) > 0;
        log.info("Logout processed: refreshTokenRevocationStaged={}", revoked);
        return new LogoutResult(revoked);
    }

    private String sha256Hex(String s) {
        try {
            var md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}