package com.example.demo.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request to add/update an address under customer profile.
 */
public record AddressRequest(
	@NotBlank(message = "Address line one is required") 
	String addressLineOne,
	
	String addressLineTwo,
	
	@NotBlank(message = "City is required") 
	String city,
	
	@NotBlank(message = "State is required") 
	String state,
	
	@NotBlank(message = "Postal code is required") 
	String postalCode,
	
	@NotBlank(message = "Country is required") 
	String country,
	
	@NotBlank(message = "Address type is required") 
	String addressType) {
}
