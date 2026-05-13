package com.example.demo.dto;

import com.example.demo.model.UserRole;

/**
 * Registration response after auth setup.
 * Includes access token and created profile DB id (customerId or vendorId).
 */
public record RegisterResponse(
	Long customerId,
	Long vendorId,
	String accessToken,
	String tokenType,
	Long expiresInSeconds,
	UserRole role) {
}
