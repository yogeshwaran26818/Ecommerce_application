package com.example.demo.security;

import com.example.demo.model.UserRole;

public record JwtPrincipal(Long userId, String email, UserRole role) {
}
