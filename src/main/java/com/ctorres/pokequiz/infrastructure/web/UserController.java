package com.ctorres.pokequiz.infrastructure.web;

import com.ctorres.pokequiz.application.port.in.user.register.RegisterCommand;
import com.ctorres.pokequiz.application.usecase.user.UserService;
import com.ctorres.pokequiz.infrastructure.web.api.ApiResponse;
import com.ctorres.pokequiz.infrastructure.web.request.auth.RegisterRequest;
import com.ctorres.pokequiz.infrastructure.web.response.auth.TokenResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<TokenResponse>> register(
            @RequestBody RegisterRequest req,
            @RequestHeader(value = "User-Agent", required = false) String ua,
            @RequestHeader(value = "X-Forwarded-For", required = false) String xff,
            HttpServletRequest http) {
        var ip = xff != null ? xff : http.getRemoteAddr();
        var response = userService.register(new RegisterCommand(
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
}
