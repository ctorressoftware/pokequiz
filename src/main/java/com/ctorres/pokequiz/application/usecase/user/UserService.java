package com.ctorres.pokequiz.application.usecase.user;

import com.ctorres.pokequiz.application.port.in.user.register.RegisterCommand;
import com.ctorres.pokequiz.application.port.in.user.register.RegisterResult;
import com.ctorres.pokequiz.application.port.in.user.register.RegisterUseCase;
import com.ctorres.pokequiz.application.port.out.*;
import com.ctorres.pokequiz.application.usecase.auth.RefreshTokenIssuer;
import com.ctorres.pokequiz.application.usecase.auth.exception.WeakPasswordException;
import com.ctorres.pokequiz.domain.model.auth.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.stream.Collectors;

@Service
public class UserService implements RegisterUseCase {
    private final TokenIssuer tokenIssuer;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final RoleRepository roleRepository;
    private final RefreshTokenIssuer refreshTokenIssuer;
    private final MetricManager metricManager;
    private final LogManager log;

    public UserService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder,
            TokenIssuer tokenIssuer,
            RefreshTokenIssuer refreshTokenIssuer,
            MetricManager metricManager,
            LogManager log) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenIssuer = tokenIssuer;
        this.refreshTokenIssuer = refreshTokenIssuer;
        this.metricManager = metricManager;
        this.log = log;
    }

    @Transactional
    public RegisterResult register(RegisterCommand command) {
        if (!isStrongPassword(command.password())) throw new WeakPasswordException();
        var user = User.create(command.username(), passwordEncoder.encode(command.password()));
        var roleUser = roleRepository.findByName("USER")
                .orElseThrow(() -> new IllegalStateException("Role USER not seeded"));
        user.roles().add(roleUser);
        userRepository.save(user);
        var access = tokenIssuer.issueAccessToken(
                user.id(),
                user.username(),
                user.roles().stream()
                        .map(role -> "ROLE_" + role.name())
                        .collect(Collectors.toList()));

        var refreshToken = refreshTokenIssuer.issueRefreshToken(user, command.ip(), command.userAgent());

        metricManager.incrementAfterCommit(
                "pokequiz.users.registered",
                Map.of()
        );

        log.info("User registration staged: userId={}; awaiting commit", user.id());
        return RegisterResult.of(access, refreshToken.value());
    }

    private boolean isStrongPassword(String password) {
        final int MIN_LENGTH = 8;
        final String SPECIAL_CHARACTERS_REGEX = "[^a-zA-Z0-9\\s]";

        if (password.length() < MIN_LENGTH) return false;
        if (!hasNoEmojis(password)) return false;
        if (password.codePoints().noneMatch(Character::isUpperCase)) return false;
        if (password.codePoints().noneMatch(Character::isLowerCase)) return false;
        if (password.codePoints().noneMatch(Character::isDigit)) return false;
        return password.codePoints().anyMatch(c ->
                Character.toString(c).matches(SPECIAL_CHARACTERS_REGEX));
    }

    private boolean hasNoEmojis(String text) {
        return text.codePoints().noneMatch(cp ->
                Character.isEmoji(cp) && !Character.isDigit(cp) && !Character.isLetter(cp));
    }
}
