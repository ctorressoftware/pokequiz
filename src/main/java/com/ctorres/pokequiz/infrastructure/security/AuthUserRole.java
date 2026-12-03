package com.ctorres.pokequiz.infrastructure.security;

import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.security.core.GrantedAuthority;

public class AuthUserRole implements GrantedAuthority {
    private final UUID id;
    private final String name;
    private final String description;
    private final boolean active;

    public AuthUserRole(UUID id, String name, String description, boolean active) {
        this.id = id;
        this.name = normalizeRole(name);
        this.description = description;
        this.active = active;
    }

    @Override
    public @Nullable String getAuthority() {
        return name;
    }

    public UUID getId() {
        return id;
    }

    public String getDescription() {
        return description;
    }

    public boolean isActive() {
        return active;
    }

    private String normalizeRole(String roleName) {
        String ROLE_PREFIX = "ROLE_";
        if (roleName.startsWith(ROLE_PREFIX)) return roleName;
        return ROLE_PREFIX + roleName;
    }
}
