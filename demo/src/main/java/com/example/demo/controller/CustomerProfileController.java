package com.example.demo.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.dto.AddressRequest;
import com.example.demo.dto.CustomerProfileRequest;
import com.example.demo.dto.CustomerProfileResponse;
import com.example.demo.model.Address;
import com.example.demo.model.Customer;
import com.example.demo.repository.AddressRepository;
import com.example.demo.repository.CustomerRepository;
import com.example.demo.security.AuthenticatedUserService;

import jakarta.validation.Valid;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Profile endpoints for customers.
 * Phase 2 of registration: Complete profile after initial account creation.
 */
@RestController
@RequestMapping("/api/profile/customer")
@PreAuthorize("hasRole('CUSTOMER')")
public class CustomerProfileController extends BaseController {

    private final CustomerRepository customerRepository;
    private final AddressRepository addressRepository;
    private final AuthenticatedUserService authenticatedUserService;

    public CustomerProfileController(CustomerRepository customerRepository, AddressRepository addressRepository,
            AuthenticatedUserService authenticatedUserService) {
        this.customerRepository = customerRepository;
        this.addressRepository = addressRepository;
        this.authenticatedUserService = authenticatedUserService;
    }

    /**
     * PUT /api/profile/customer
     * Complete customer profile after registration (Phase 2).
     * Updates name, phoneNumber.
     */
    @PutMapping
    public ResponseEntity<CustomerProfileResponse> updateProfile(@Valid @RequestBody CustomerProfileRequest request) {
        Customer customer = authenticatedUserService.getCurrentCustomer();
        
        customer.setName(request.name());
        customer.setPhoneNumber(request.phoneNumber());

        Customer updated = customerRepository.save(customer);
        return ResponseEntity.ok(toProfileResponse(updated));
    }

    /**
     * GET /api/profile/customer
     * Get own customer profile.
     */
    @GetMapping
    public ResponseEntity<CustomerProfileResponse> getProfile() {
        Customer customer = authenticatedUserService.getCurrentCustomer();
        return ResponseEntity.ok(toProfileResponse(customer));
    }

    /**
     * POST /api/profile/customer/addresses
     * Add new address to own profile.
     */
    @PostMapping("/addresses")
    public ResponseEntity<Map<String, Object>> createAddress(@Valid @RequestBody AddressRequest request) {
        Customer customer = authenticatedUserService.getCurrentCustomer();

        Address address = new Address();
        address.setAddressLineOne(request.addressLineOne());
        address.setAddressLineTwo(request.addressLineTwo());
        address.setCity(request.city());
        address.setState(request.state());
        address.setPostalCode(request.postalCode());
        address.setCountry(request.country());
        address.setAddressType(request.addressType());
        address.setCustomer(customer);

        Address saved = addressRepository.save(address);
        return ResponseEntity.status(HttpStatus.CREATED).body(toAddressResponse(saved));
    }

    /**
     * GET /api/profile/customer/addresses
     * List all addresses for own profile.
     */
    @GetMapping("/addresses")
    public ResponseEntity<List<Map<String, Object>>> getAllAddresses() {
        Long customerId = authenticatedUserService.getCurrentCustomer().getId();
        List<Map<String, Object>> addresses = addressRepository.findAllByCustomerId(customerId)
                .stream()
                .map(this::toAddressResponse)
                .toList();
        return ResponseEntity.ok(addresses);
    }

    /**
     * GET /api/profile/customer/addresses/{addrId}
     * Get one address by ID (scoped to own profile).
     */
    @GetMapping("/addresses/{addrId}")
    public ResponseEntity<Map<String, Object>> getAddress(@PathVariable Long addrId) {
        Long customerId = authenticatedUserService.getCurrentCustomer().getId();
        Address address = addressRepository.findByIdAndCustomerId(addrId, customerId)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Address not found"));
        return ResponseEntity.ok(toAddressResponse(address));
    }

    /**
     * DELETE /api/profile/customer/addresses/{addrId}
     * Delete one address (scoped to own profile).
     */
    @DeleteMapping("/addresses/{addrId}")
    public ResponseEntity<Void> deleteAddress(@PathVariable Long addrId) {
        Long customerId = authenticatedUserService.getCurrentCustomer().getId();
        Address address = addressRepository.findByIdAndCustomerId(addrId, customerId)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Address not found"));
        addressRepository.delete(address);
        return ResponseEntity.noContent().build();
    }

    private CustomerProfileResponse toProfileResponse(Customer customer) {
        return new CustomerProfileResponse(
            customer.getId(),
                customer.getName(),
                customer.getEmail(),
                customer.getPhoneNumber(),
                customer.getCreatedAt()
        );
    }

    private Map<String, Object> toAddressResponse(Address address) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", address.getId());
        response.put("addressLineOne", address.getAddressLineOne());
        response.put("addressLineTwo", address.getAddressLineTwo());
        response.put("city", address.getCity());
        response.put("state", address.getState());
        response.put("postalCode", address.getPostalCode());
        response.put("country", address.getCountry());
        response.put("addressType", address.getAddressType());
        response.put("customerId", address.getCustomer().getId());
        return response;
    }
}
