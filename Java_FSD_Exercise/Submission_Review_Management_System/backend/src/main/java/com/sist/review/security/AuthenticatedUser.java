package com.sist.review.security;

import com.sist.review.model.Role;

/** Principal placed in the SecurityContext after a JWT is validated. */
public record AuthenticatedUser(String id, String email, Role role) {
}
