package com.example.demo.dto;

import java.time.LocalDateTime;

/**
 * Response for customer profile (GET /api/profile/customer).
 */
public record CustomerProfileResponse(
	Long customerId,
	String name,
	String email,
	String phoneNumber,
	LocalDateTime createdAt) {
}
