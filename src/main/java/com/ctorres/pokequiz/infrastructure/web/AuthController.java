package com.ctorres.pokequiz.infrastructure.web;

import com.ctorres.pokequiz.application.port.in.auth.login.LoginCommand;
import com.ctorres.pokequiz.application.port.in.auth.logout.LogoutCommand;
import com.ctorres.pokequiz.application.port.in.auth.refresh.RefreshCommand;
import com.ctorres.pokequiz.infrastructure.web.api.ApiResponse;
import com.ctorres.pokequiz.application.usecase.auth.AuthenticationOrchestrator;
import com.ctorres.pokequiz.infrastructure.web.request.auth.LoginRequest;
import com.ctorres.pokequiz.infrastructure.web.request.auth.RefreshRequest;
import com.ctorres.pokequiz.infrastructure.web.response.auth.TokenResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth/sessions")
@Tag(name = "Authentication Sessions", description = "Endpoints for managing user login sessions and tokens")
public class AuthController {

    private final AuthenticationOrchestrator auth;

    public AuthController(AuthenticationOrchestrator auth) {
        this.auth = auth;
    }

    @Operation(
            summary = "Create a new session (Login)",
            description = "Authenticates user credentials and returns a new access token and refresh token."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Session created successfully")
    })
    @PostMapping
    public ResponseEntity<ApiResponse<TokenResponse>> login(
            @RequestBody LoginRequest req,
            @RequestHeader(value = "User-Agent", required = false) String ua,
            @RequestHeader(value = "X-Forwarded-For", required = false) String xff,
            HttpServletRequest http) {
        var ip = xff != null ? xff : http.getRemoteAddr();
        var response = auth.login(new LoginCommand(
                req.getUsername(),
                req.getPassword(),
                ip,
                ua
        ));

        return ResponseEntity.ok(ApiResponse.success(TokenResponse.builder()
                .accessToken(response.accessToken())
                .refreshToken(response.refreshToken())
                .build()
        ));
    }

    @Operation(
            summary = "Refresh current session",
            description = "Rotates the current session using a valid refresh token and issues new tokens."
    )
    @PutMapping("/current")
    public ResponseEntity<ApiResponse<TokenResponse>> refresh(
            @RequestBody RefreshRequest req,
            @RequestHeader(value = "User-Agent", required = false) String ua,
            @RequestHeader(value = "X-Forwarded-For", required = false) String xff,
            HttpServletRequest http) {
        var ip = xff != null ? xff : http.getRemoteAddr();
        var response = auth.refresh(new RefreshCommand(
                req.getRefreshToken(),
                ip,
                ua
        ));

        return ResponseEntity.ok(ApiResponse.success(TokenResponse.builder()
                .accessToken(response.accessToken())
                .refreshToken(response.refreshToken())
                .build()
        ));
    }

    @Operation(
            summary = "Terminate current session (Logout)",
            description = "Revokes the active refresh token and ends the current user session."
    )
    @DeleteMapping("/current")
    public ResponseEntity<ApiResponse<Void>> logout(@RequestBody RefreshRequest req) {
        auth.logout(new LogoutCommand(req.getRefreshToken()));
        return ResponseEntity.ok(ApiResponse.success(null));
    }
}