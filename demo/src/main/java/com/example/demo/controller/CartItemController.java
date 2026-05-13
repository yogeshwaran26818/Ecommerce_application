package com.example.demo.controller;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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

import com.example.demo.model.Cart;
import com.example.demo.model.CartItem;
import com.example.demo.model.Customer;
import com.example.demo.model.Product;
import com.example.demo.repository.CartItemRepository;
import com.example.demo.repository.CartRepository;
import com.example.demo.repository.ProductRepository;
import com.example.demo.security.AuthenticatedUserService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Cart Items endpoints (nested under /api/carts/{cartId}/items).
 * Updated for Amazon-style REST structure.
 */
@RestController
@RequestMapping("/api/carts/{cartId}/items")
@PreAuthorize("hasRole('CUSTOMER')")
public class CartItemController extends BaseController {

    private final CartItemRepository cartItemRepository;
    private final CartRepository cartRepository;
    private final ProductRepository productRepository;
    private final AuthenticatedUserService authenticatedUserService;

    public CartItemController(CartItemRepository cartItemRepository, CartRepository cartRepository,
            ProductRepository productRepository, AuthenticatedUserService authenticatedUserService) {
        this.cartItemRepository = cartItemRepository;
        this.cartRepository = cartRepository;
        this.productRepository = productRepository;
        this.authenticatedUserService = authenticatedUserService;
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> createCartItem(
            @PathVariable Long cartId,
            @Valid @RequestBody CartItemRequest request) {
        Customer customer = authenticatedUserService.getCurrentCustomer();
        Long customerId = customer.getId();
        Cart cart = cartRepository.findByIdAndCustomerId(cartId, customer.getId())
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Cart not found"));
        Product product = findById(productRepository, request.productId(), "Product");

        if (product.getStockQuantity() == null || product.getStockQuantity() <= 0) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Out of stock for product: " + product.getProductName());
        }

        return cartItemRepository.findByCartIdAndProductIdAndCartCustomerId(cartId, request.productId(), customerId)
                .map(existing -> {
                    int nextQuantity = existing.getQuantity() + request.quantity();
                    if (nextQuantity > product.getStockQuantity()) {
                        throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST,
                                "Out of stock for product: " + product.getProductName()
                                        + ". Available quantity: " + product.getStockQuantity());
                    }

                    existing.setQuantity(nextQuantity);
                    existing.setUnitPrice(request.unitPrice());
                    existing.setAddedAt(request.addedAt() != null ? request.addedAt() : LocalDateTime.now());
                    CartItem updated = cartItemRepository.save(existing);
                    return ResponseEntity.ok(toCartItemResponse(updated));
                })
                .orElseGet(() -> {
                    if (request.quantity() > product.getStockQuantity()) {
                        throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST,
                                "Out of stock for product: " + product.getProductName()
                                        + ". Available quantity: " + product.getStockQuantity());
                    }

                    CartItem cartItem = new CartItem();
                    cartItem.setQuantity(request.quantity());
                    cartItem.setUnitPrice(request.unitPrice());
                    cartItem.setAddedAt(request.addedAt() != null ? request.addedAt() : LocalDateTime.now());
                    cartItem.setCart(cart);
                    cartItem.setProduct(product);

                    CartItem saved = cartItemRepository.save(cartItem);
                    return ResponseEntity.status(HttpStatus.CREATED).body(toCartItemResponse(saved));
                });
    }

    @GetMapping
    public ResponseEntity<List<Map<String, Object>>> getAllCartItems(@PathVariable Long cartId) {
        Customer customer = authenticatedUserService.getCurrentCustomer();
        cartRepository.findByIdAndCustomerId(cartId, customer.getId())
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Cart not found"));
        List<Map<String, Object>> items = cartItemRepository.findAllByCartIdAndCartCustomerId(cartId, customer.getId()).stream()
                .map(this::toCartItemResponse)
                .toList();
        return ResponseEntity.ok(items);
    }

    @GetMapping("/{itemId}")
    public ResponseEntity<Map<String, Object>> getCartItem(
            @PathVariable Long cartId,
            @PathVariable Long itemId) {
        Customer customer = authenticatedUserService.getCurrentCustomer();
        CartItem cartItem = cartItemRepository.findByIdAndCartCustomerId(itemId, customer.getId())
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND,
                        "CartItem not found"));
        return ResponseEntity.ok(toCartItemResponse(cartItem));
    }

    @PutMapping("/{itemId}")
    public ResponseEntity<Map<String, Object>> updateCartItemQuantity(
            @PathVariable Long cartId,
            @PathVariable Long itemId,
            @Valid @RequestBody CartItemQuantityUpdateRequest request) {
        Customer customer = authenticatedUserService.getCurrentCustomer();
        CartItem cartItem = cartItemRepository.findByIdAndCartCustomerId(itemId, customer.getId())
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND,
                        "CartItem not found"));

        if (!cartItem.getCart().getId().equals(cartId)) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND, "CartItem not found");
        }

        Long productId = cartItem.getProduct().getId();
        Product product = findById(productRepository, productId, "Product");
        Integer stockQuantity = product.getStockQuantity();
        if (stockQuantity == null || stockQuantity <= 0 || request.quantity() > stockQuantity) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Out of stock for product: " + product.getProductName()
                            + ". Available quantity: " + (stockQuantity == null ? 0 : stockQuantity));
        }

        cartItem.setQuantity(request.quantity());
        CartItem updated = cartItemRepository.save(cartItem);
        return ResponseEntity.ok(toCartItemResponse(updated));
    }

    @DeleteMapping("/{itemId}")
    public ResponseEntity<Void> deleteCartItem(
            @PathVariable Long cartId,
            @PathVariable Long itemId) {
        Customer customer = authenticatedUserService.getCurrentCustomer();
        CartItem cartItem = cartItemRepository.findByIdAndCartCustomerId(itemId, customer.getId())
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND,
                        "CartItem not found"));
        cartItemRepository.delete(cartItem);
        return ResponseEntity.noContent().build();
    }

    private Map<String, Object> toCartItemResponse(CartItem cartItem) {
                Long productId = cartItem.getProduct().getId();
                Product product = findById(productRepository, productId, "Product");

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", cartItem.getId());
        response.put("quantity", cartItem.getQuantity());
        response.put("unitPrice", cartItem.getUnitPrice());
        response.put("addedAt", cartItem.getAddedAt());
        response.put("cartId", cartItem.getCart().getId());
                response.put("productId", productId);
                response.put("productName", product.getProductName());
                response.put("stockQuantity", product.getStockQuantity());
        return response;
    }

    public record CartItemRequest(
            @NotNull(message = "Quantity is required") @Positive(message = "Quantity must be positive") Integer quantity,
            @NotNull(message = "Unit price is required") @Positive(message = "Unit price must be positive") BigDecimal unitPrice,
            LocalDateTime addedAt,
            @NotNull(message = "Product id is required") @Positive(message = "Product id must be positive") Long productId) {
    }

    public record CartItemQuantityUpdateRequest(
            @NotNull(message = "Quantity is required") @Positive(message = "Quantity must be positive") Integer quantity) {
    }
}

