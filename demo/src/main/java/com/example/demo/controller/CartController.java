package com.example.demo.controller;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.model.Cart;
import com.example.demo.model.Customer;
import com.example.demo.repository.CartRepository;
import com.example.demo.security.AuthenticatedUserService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Cart endpoints (updated for Amazon-style REST).
 * Removed: GET /api/carts (list all)
 */
@RestController
@RequestMapping("/api/carts")
@PreAuthorize("hasRole('CUSTOMER')")
public class CartController extends BaseController {

    private final CartRepository cartRepository;
    private final AuthenticatedUserService authenticatedUserService;

    public CartController(CartRepository cartRepository, AuthenticatedUserService authenticatedUserService) {
        this.cartRepository = cartRepository;
        this.authenticatedUserService = authenticatedUserService;
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> createCart(@Valid @RequestBody CartRequest request) {
        Customer customer = authenticatedUserService.getCurrentCustomer();
        if (!customer.getId().equals(request.customerId())) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.FORBIDDEN,
                    "You can only create a cart for your own customer profile");
        }

        return cartRepository.findByCustomerId(customer.getId())
                .map(existing -> ResponseEntity.ok(toCartResponse(existing)))
                .orElseGet(() -> {
                    Cart cart = new Cart();
                    cart.setCreatedAt(request.createdAt() != null ? request.createdAt() : LocalDateTime.now());
                    cart.setCustomer(customer);

                    Cart saved = cartRepository.save(cart);
                    return ResponseEntity.status(HttpStatus.CREATED).body(toCartResponse(saved));
                });
    }

    @GetMapping("/{id}")
    public Map<String, Object> getCart(@PathVariable Long id) {
        Customer customer = authenticatedUserService.getCurrentCustomer();
        Cart cart = cartRepository.findByIdAndCustomerId(id, customer.getId())
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Cart not found"));
        return toCartResponse(cart);
    }

    private Map<String, Object> toCartResponse(Cart cart) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", cart.getId());
        response.put("createdAt", cart.getCreatedAt());
        response.put("customerId", cart.getCustomer().getId());
        return response;
    }

    public record CartRequest(LocalDateTime createdAt,
            @NotNull(message = "Customer id is required") @Positive(message = "Customer id must be positive") Long customerId) {
    }
}

