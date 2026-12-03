package com.ctorres.pokequiz.infrastructure.security;

import com.ctorres.pokequiz.infrastructure.persistence.repository.SpringDataUserRepository;
import org.jspecify.annotations.NullMarked;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final SpringDataUserRepository users;

    public CustomUserDetailsService(SpringDataUserRepository users) {
        this.users = users;
    }

    @Override
    @NullMarked
    public UserDetails loadUserByUsername(String username) {

        var user = users.findByUsernameAndActiveTrue(username)
                .orElseThrow(() -> new UsernameNotFoundException(username));

        var roles = user.getRoles().stream().map(role -> new AuthUserRole(
                role.getId(),
                role.getName(),
                role.getDescription(),
                role.isActive())
        ).toList();

        return new AuthUser(
                user.getId(),
                user.getUsername(),
                user.getPasswordHash(),
                user.isActive(),
                true,
                true,
                true,
                roles
        );
    }
}