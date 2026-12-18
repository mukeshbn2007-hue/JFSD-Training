package com.sist.review.service;

import com.sist.review.dto.AuthResponse;
import com.sist.review.dto.LoginRequest;
import com.sist.review.dto.RegisterRequest;
import com.sist.review.dto.UserResponse;
import com.sist.review.exception.ApiException;
import com.sist.review.model.User;
import com.sist.review.repository.UserRepository;
import com.sist.review.security.JwtService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;

    public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwt) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
    }

    public AuthResponse register(RegisterRequest req) {
        String email = req.email().trim().toLowerCase();
        if (users.existsByEmail(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "Email is already registered");
        }
        User user = new User(req.name().trim(), email, encoder.encode(req.password()), req.role());
        try {
            user = users.save(user);
        } catch (DuplicateKeyException e) {
            throw new ApiException(HttpStatus.CONFLICT, "Email is already registered");
        }
        return toAuth(user);
    }

    public AuthResponse login(LoginRequest req) {
        User user = users.findByEmail(req.email().trim().toLowerCase())
                .orElseThrow(() -> new BadCredentialsException("bad credentials"));
        if (!encoder.matches(req.password(), user.getPasswordHash())) {
            throw new BadCredentialsException("bad credentials");
        }
        return toAuth(user);
    }

    public UserResponse me(String userId) {
        return users.findById(userId)
                .map(UserResponse::from)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private AuthResponse toAuth(User user) {
        return new AuthResponse(jwt.generateToken(user.getId(), user.getEmail(), user.getRole()), UserResponse.from(user));
    }
}
