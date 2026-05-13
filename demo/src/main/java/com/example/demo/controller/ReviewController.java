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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.model.Customer;
import com.example.demo.model.Product;
import com.example.demo.model.Review;
import com.example.demo.repository.ProductRepository;
import com.example.demo.repository.ReviewRepository;
import com.example.demo.security.AuthenticatedUserService;

@RestController
@RequestMapping("/api/reviews")
@PreAuthorize("hasRole('CUSTOMER')")
public class ReviewController extends BaseController {

    private final ReviewRepository reviewRepository;
    private final ProductRepository productRepository;
    private final AuthenticatedUserService authenticatedUserService;

    public ReviewController(ReviewRepository reviewRepository, ProductRepository productRepository,
            AuthenticatedUserService authenticatedUserService) {
        this.reviewRepository = reviewRepository;
        this.productRepository = productRepository;
        this.authenticatedUserService = authenticatedUserService;
    }

    @GetMapping("/{id}")
    public Map<String, Object> getReview(@PathVariable Long id) {
        Long customerId = authenticatedUserService.getCurrentCustomer().getId();
        Review review = reviewRepository.findByIdAndCustomerId(id, customerId)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Review not found"));
        return toReviewResponse(review);
    }

    @GetMapping
    public List<Map<String, Object>> getAllReviews() {
        Long customerId = authenticatedUserService.getCurrentCustomer().getId();
        return reviewRepository.findAllByCustomerId(customerId).stream().map(this::toReviewResponse).toList();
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

}
