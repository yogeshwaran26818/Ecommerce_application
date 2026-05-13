package com.example.demo.dto;

import java.time.LocalDateTime;

/**
 * Response for vendor profile (GET /api/profile/vendor).
 */
public record VendorProfileResponse(
	Long vendorId,
	String vendorName,
	String email,
	String phoneNumber,
	Integer gstNumber,
	LocalDateTime createdAt) {
}
