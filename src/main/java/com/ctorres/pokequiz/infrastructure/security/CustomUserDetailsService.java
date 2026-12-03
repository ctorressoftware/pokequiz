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

    @Override @NullMarked
    public UserDetails loadUserByUsername(String username) {

        var user = users.findByUsernameAndActiveTrue(username)
                .orElseThrow(() -> new UsernameNotFoundException(username));

        var auths = user.getRoles().stream()
                .map(role -> new AuthUserRole(
                        role.getId(),
                        "ROLE_" + role.getName(), // TODO: check if it's better to write "ROLE_" directly in the AuthRole class
                        role.getDescription(),
                        role.isActive()
                ))
                .toList();

        return new AuthUser(
                user.getId(),
                user.getUsername(),
                user.getPasswordHash(),
                user.isActive(),
                true,
                true,
                true,
                auths);
    }
}