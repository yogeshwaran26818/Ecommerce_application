package com.example.demo.dto;

import com.example.demo.model.UserRole;

public record LoginResponse(String accessToken, String tokenType, long expiresInSeconds, UserRole role) {
}
