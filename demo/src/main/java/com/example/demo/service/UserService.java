package com.example.demo.service;

import java.time.LocalDateTime;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.example.demo.dto.LoginRequest;
import com.example.demo.dto.LoginResponse;
import com.example.demo.dto.RegisterRequest;
import com.example.demo.dto.RegisterResponse;
import com.example.demo.model.Customer;
import com.example.demo.model.User;
import com.example.demo.model.UserRole;
import com.example.demo.model.Vendor;
import com.example.demo.repository.CustomerRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.repository.VendorRepository;
import com.example.demo.security.JwtTokenService;
import com.example.demo.security.TokenBlacklistService;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final CustomerRepository customerRepository;
    private final VendorRepository vendorRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;
    private final TokenBlacklistService tokenBlacklistService;

    public UserService(UserRepository userRepository, CustomerRepository customerRepository,
            VendorRepository vendorRepository, PasswordEncoder passwordEncoder,
            JwtTokenService jwtTokenService, TokenBlacklistService tokenBlacklistService) {
        this.userRepository = userRepository;
        this.customerRepository = customerRepository;
        this.vendorRepository = vendorRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
        this.tokenBlacklistService = tokenBlacklistService;
    }

    @Transactional
    public RegisterResponse registerCustomer(RegisterRequest request) {
        return register(request, UserRole.CUSTOMER);
    }

    @Transactional
    public RegisterResponse registerVendor(RegisterRequest request) {
        return register(request, UserRole.VENDOR);
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        if (request == null || isBlank(request.email()) || isBlank(request.password())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email and password are required");
        }

        String normalizedEmail = request.email().trim().toLowerCase();
        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials"));

        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
        }

        String accessToken = jwtTokenService.generateToken(user);
        return new LoginResponse(accessToken, "Bearer", jwtTokenService.getExpirationSeconds(), user.getRole());
    }

    public void logout(String bearerToken) {
        if (isBlank(bearerToken) || !bearerToken.startsWith("Bearer ")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Authorization Bearer token is required");
        }

        String token = bearerToken.substring(7).trim();
        if (token.isEmpty() || !jwtTokenService.isTokenValid(token)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid or expired token");
        }

        tokenBlacklistService.blacklist(token, jwtTokenService.getExpiry(token));
    }

    /**
     * Two-phase registration: Phase 1
     * Creates User account and minimal Customer/Vendor record with Amazon-style ID
     * Customer/Vendor must complete their profile in Phase 2 via PUT /api/profile/{customer|vendor}
     */
    private RegisterResponse register(RegisterRequest request, UserRole role) {
        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmail(normalizedEmail)
                || customerRepository.existsByEmail(normalizedEmail)
                || vendorRepository.existsByEmail(normalizedEmail)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already registered");
        }

        // Phase 1: Create User with minimal info
        User user = new User();
        user.setName(request.name().trim());
        user.setEmail(normalizedEmail);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole(role);

        User saved = userRepository.save(user);

        String accessToken = jwtTokenService.generateToken(saved);

        // Create minimal Customer or Vendor record
        if (role == UserRole.CUSTOMER) {
            Customer customer = new Customer();
            customer.setName(request.name().trim());
            customer.setEmail(normalizedEmail);
            customer.setCreatedAt(LocalDateTime.now());
            customer.setUser(saved);
            Customer created = customerRepository.save(customer);
            
            return new RegisterResponse(created.getId(), null, accessToken, "Bearer", jwtTokenService.getExpirationSeconds(), saved.getRole());
        } else {
            Vendor vendor = new Vendor();
            vendor.setVendorName(request.name().trim());
            vendor.setEmail(normalizedEmail);
            vendor.setCreatedAt(LocalDateTime.now());
            vendor.setUser(saved);
            Vendor created = vendorRepository.save(vendor);
            
            return new RegisterResponse(null, created.getId(), accessToken, "Bearer", jwtTokenService.getExpirationSeconds(), saved.getRole());
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}

