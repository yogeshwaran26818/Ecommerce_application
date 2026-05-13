package com.example.demo.controller;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.model.Customer;
import com.example.demo.model.Product;
import com.example.demo.model.Review;
import com.example.demo.repository.ProductRepository;
import com.example.demo.repository.ReviewRepository;
import com.example.demo.security.AuthenticatedUserService;

/**
 * Reviews nested under /api/products/{productId}/reviews (Amazon-style nesting).
 * POST: CUSTOMER only (ownership check for customerId)
 * GET: PUBLIC or authenticated
 */
@RestController
@RequestMapping("/api/products/{productId}/reviews")
public class ReviewNestedController extends BaseController {

    private final ReviewRepository reviewRepository;
    private final ProductRepository productRepository;
    private final AuthenticatedUserService authenticatedUserService;

    public ReviewNestedController(ReviewRepository reviewRepository, ProductRepository productRepository,
            AuthenticatedUserService authenticatedUserService) {
        this.reviewRepository = reviewRepository;
        this.productRepository = productRepository;
        this.authenticatedUserService = authenticatedUserService;
    }

    @PostMapping
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<Map<String, Object>> createReview(
            @PathVariable Long productId,
            @Valid @RequestBody ReviewRequest request) {
        Product product = findById(productRepository, productId, "Product");
        Customer customer = authenticatedUserService.getCurrentCustomer();

        if (!customer.getId().equals(request.customerId())) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.FORBIDDEN,
                    "You can only create reviews for your own customer profile");
        }

        Review review = new Review();
        review.setRating(request.rating());
        review.setComment(request.comment());
        review.setCreatedAt(request.createdAt() != null ? request.createdAt() : LocalDateTime.now());
        review.setProduct(product);
        review.setCustomer(customer);

        Review saved = reviewRepository.save(review);
        return ResponseEntity.status(HttpStatus.CREATED).body(toReviewResponse(saved));
    }

    /**
     * GET /api/products/{productId}/reviews
     * Get all reviews for a product (PUBLIC or authenticated).
     */
    @GetMapping
    public ResponseEntity<List<Map<String, Object>>> getAllProductReviews(@PathVariable Long productId) {
        // Verify product exists
        findById(productRepository, productId, "Product");
        List<Map<String, Object>> reviews = reviewRepository.findAllByProductId(productId).stream()
                .map(this::toReviewResponse)
                .toList();
        return ResponseEntity.ok(reviews);
    }

    private Map<String, Object> toReviewResponse(Review review) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", review.getId());
        response.put("rating", review.getRating());
        response.put("comment", review.getComment());
        response.put("createdAt", review.getCreatedAt());
        response.put("productId", review.getProduct().getId());
        response.put("customerId", review.getCustomer().getId());
        return response;
    }

    public record ReviewRequest(
            @NotNull(message = "Rating is required") @Positive(message = "Rating must be positive") Integer rating,
            @NotBlank(message = "Comment is required") String comment,
            LocalDateTime createdAt,
            @NotNull(message = "Customer id is required") @Positive(message = "Customer id must be positive") Long customerId) {
    }
}
