package com.sist.review.dto;

import com.sist.review.model.Role;
import com.sist.review.model.User;

public record UserResponse(String id, String name, String email, Role role) {
    public static UserResponse from(User u) {
        return new UserResponse(u.getId(), u.getName(), u.getEmail(), u.getRole());
    }
}
