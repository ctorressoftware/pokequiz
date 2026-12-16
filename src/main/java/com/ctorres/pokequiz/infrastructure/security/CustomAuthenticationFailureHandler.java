package com.ctorres.pokequiz.infrastructure.security;

import com.ctorres.pokequiz.application.port.out.LogManager;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class CustomAuthenticationFailureHandler implements AuthenticationFailureHandler {

    private final LogManager log;

    public CustomAuthenticationFailureHandler(LogManager log) {
        this.log = log;
    }

    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
            throws IOException, ServletException {
        log.debug("Authentication filter rejected request: causeType={}", exception.getClass().getSimpleName());
    }
}
