package com.example.demo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request to complete customer profile after registration.
 */
public record CustomerProfileRequest(
	@NotBlank(message = "Name is required") 
	@Size(max = 150, message = "Name is too long") 
	String name,
	
	@NotBlank(message = "Phone number is required") 
	String phoneNumber) {
}
