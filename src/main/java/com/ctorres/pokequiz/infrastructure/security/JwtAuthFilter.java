package com.ctorres.pokequiz.infrastructure.security;

import com.ctorres.pokequiz.application.port.out.LogManager;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.jspecify.annotations.NonNull;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtTokenIssuer jwt;
    private final CustomUserDetailsService uds;
    private final LogManager log;

    public JwtAuthFilter(JwtTokenIssuer jwt, CustomUserDetailsService uds, LogManager log) {
        this.jwt = jwt;
        this.uds = uds;
        this.log = log;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest req,
            @NonNull HttpServletResponse res,
            @NonNull FilterChain chain
    ) throws java.io.IOException, jakarta.servlet.ServletException {

        var header = req.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith("Bearer ")) {
            var token = header.substring(7);
            try {
                var username = jwt.getSubject(token);
                var userDetails = uds.loadUserByUsername(username);
                var auth = new UsernamePasswordAuthenticationToken(
                        userDetails,
                        null,
                        userDetails.getAuthorities()
                );

                auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(req));
                SecurityContextHolder.getContext().setAuthentication(auth);
            } catch (JwtException | IllegalArgumentException | UsernameNotFoundException e) {
                log.debug("Bearer authentication rejected: causeType={}", e.getClass().getSimpleName());
            } catch (Exception e) {
                log.error("Unexpected bearer authentication failure: causeType={}", e.getClass().getSimpleName());
            }
        }
        chain.doFilter(req, res);
    }
}

