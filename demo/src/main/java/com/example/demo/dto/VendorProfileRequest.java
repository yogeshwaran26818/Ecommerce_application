package com.example.demo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Request to complete vendor profile after registration.
 */
public record VendorProfileRequest(
	@NotBlank(message = "Vendor name is required") 
	@Size(max = 150, message = "Vendor name is too long") 
	String vendorName,
	
	@NotBlank(message = "Phone number is required") 
	String phoneNumber,
	
	@Positive(message = "GST number must be positive") 
	Integer gstNumber) {
}
