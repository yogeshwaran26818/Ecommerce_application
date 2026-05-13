package com.example.demo.security;

import org.springframework.http.HttpStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.example.demo.model.Customer;
import com.example.demo.model.Vendor;
import com.example.demo.repository.CustomerRepository;
import com.example.demo.repository.VendorRepository;

@Service
public class AuthenticatedUserService {

    private final CustomerRepository customerRepository;
    private final VendorRepository vendorRepository;
    // AUTH CONTROL: When false, authentication is bypassed and we resolve a fallback account for profile endpoints.
    private final boolean authEnabled;

    public AuthenticatedUserService(CustomerRepository customerRepository, VendorRepository vendorRepository,
            @Value("${security.auth.enabled:true}") boolean authEnabled) {
        this.customerRepository = customerRepository;
        this.vendorRepository = vendorRepository;
        this.authEnabled = authEnabled;
    }

    public JwtPrincipal getCurrentPrincipal() {
        if (!authEnabled) {
            // When auth is disabled, use a synthetic principal so downstream code can keep operating.
            return new JwtPrincipal(0L, "auth-disabled@example.local", com.example.demo.model.UserRole.CUSTOMER);
        }

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof JwtPrincipal principal)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required");
        }
        return principal;
    }

    public Customer getCurrentCustomer() {
        if (!authEnabled) {
            return customerRepository.findAll().stream()
                    .findFirst()
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
                            "Customer profile not found"));
        }

        Long userId = getCurrentPrincipal().userId();
        return customerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Customer profile not found"));
    }

    public Vendor getCurrentVendor() {
        if (!authEnabled) {
            return vendorRepository.findAll().stream()
                    .findFirst()
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
                            "Vendor profile not found"));
        }

        Long userId = getCurrentPrincipal().userId();
        return vendorRepository.findByUserId(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Vendor profile not found"));
    }
}
