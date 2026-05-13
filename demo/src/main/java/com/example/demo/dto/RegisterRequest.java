package com.example.demo.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;


/**
 * Registration payload.
 * Includes name plus auth fields; remaining profile info is collected in the profile completion phase.
 */
public record RegisterRequest(
	@NotBlank(message = "Name is required") @Size(max = 150, message = "Name is too long") String name,
	@NotBlank(message = "Email is required") @Email(message = "Email format is invalid") @Size(max = 150, message = "Email is too long") String email,
	@NotBlank(message = "Password is required")
	@Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters")
	@Pattern(regexp = "^(?=.*\\d)(?=.*[^A-Za-z0-9]).{8,72}$", message = "Password must include at least one number and one special character") String password) {
}
