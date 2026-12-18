package com.sist.review.controller;

import com.sist.review.dto.AuthResponse;
import com.sist.review.dto.LoginRequest;
import com.sist.review.dto.RegisterRequest;
import com.sist.review.dto.UserResponse;
import com.sist.review.security.AuthenticatedUser;
import com.sist.review.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class AuthController {

    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest req) {
        return auth.register(req);
    }

    @PostMapping("/auth/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest req) {
        return auth.login(req);
    }

    @GetMapping("/auth/me")
    public UserResponse me(@AuthenticationPrincipal AuthenticatedUser user) {
        return auth.me(user.id());
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP");
    }
}
