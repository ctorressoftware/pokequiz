package com.ctorres.pokequiz.infrastructure.security;

import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.security.core.GrantedAuthority;

public class AuthUserRole implements GrantedAuthority {
    private UUID id;
    String name;
    String description;
    boolean active;

    @Override
    public @Nullable String getAuthority() {
        throw new UnsupportedOperationException("Unimplemented method 'getAuthority'");
    }
    
}
