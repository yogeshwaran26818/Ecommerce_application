package com.example.demo.controller;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.model.Product;
import com.example.demo.model.Vendor;
import com.example.demo.repository.ProductRepository;
import com.example.demo.repository.ReviewRepository;
import com.example.demo.repository.VendorRepository;

/**
 * Public Vendor endpoints (no authentication required).
 * Browse vendor catalog and see vendor reviews.
 */
@RestController
@RequestMapping("/api/vendors")
public class VendorPublicController extends BaseController {

    private final VendorRepository vendorRepository;
    private final ProductRepository productRepository;
    private final ReviewRepository reviewRepository;

    public VendorPublicController(VendorRepository vendorRepository, ProductRepository productRepository,
            ReviewRepository reviewRepository) {
        this.vendorRepository = vendorRepository;
        this.productRepository = productRepository;
        this.reviewRepository = reviewRepository;
    }

    /**
     * GET /api/vendors/{vendorId}
     * Get public vendor profile (no auth required).
     */
    @GetMapping("/{vendorId}")
    public ResponseEntity<Map<String, Object>> getVendor(@PathVariable Long vendorId) {
        Vendor vendor = findById(vendorRepository, vendorId, "Vendor");
        return ResponseEntity.ok(toVendorResponse(vendor));
    }

    /**
     * GET /api/vendors/{vendorId}/products
     * Browse vendor's products (public catalog).
     */
    @GetMapping("/{vendorId}/products")
    public ResponseEntity<List<Map<String, Object>>> getVendorProducts(@PathVariable Long vendorId) {
        // Verify vendor exists
        findById(vendorRepository, vendorId, "Vendor");
        List<Map<String, Object>> products = productRepository.findAllByVendorId(vendorId).stream()
                .map(this::toProductResponse)
                .toList();
        return ResponseEntity.ok(products);
    }

    /**
     * GET /api/vendors/{vendorId}/reviews
     * See reviews for a vendor (public).
     */
    @GetMapping("/{vendorId}/reviews")
    public ResponseEntity<List<Map<String, Object>>> getVendorReviews(@PathVariable Long vendorId) {
        // Verify vendor exists
        findById(vendorRepository, vendorId, "Vendor");
        List<Map<String, Object>> reviews = reviewRepository.findAllByProductVendorId(vendorId).stream()
                .map(review -> {
                    Map<String, Object> response = new LinkedHashMap<>();
                    response.put("id", review.getId());
                    response.put("rating", review.getRating());
                    response.put("comment", review.getComment());
                    response.put("createdAt", review.getCreatedAt());
                    response.put("productId", review.getProduct().getId());
                    response.put("customerId", review.getCustomer().getId());
                    return response;
                })
                .toList();
        return ResponseEntity.ok(reviews);
    }

    private Map<String, Object> toVendorResponse(Vendor vendor) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", vendor.getId());
        response.put("vendorName", vendor.getVendorName());
        response.put("email", vendor.getEmail());
        response.put("phoneNumber", vendor.getPhoneNumber());
        response.put("createdAt", vendor.getCreatedAt());
        return response;
    }

    private Map<String, Object> toProductResponse(Product product) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", product.getId());
        response.put("productName", product.getProductName());
        response.put("description", product.getDescription());
        response.put("productImage", product.getProductImage());
        response.put("price", product.getPrice());
        response.put("stockQuantity", product.getStockQuantity());
        response.put("createdAt", product.getCreatedAt());
        response.put("categoryId", product.getCategory().getId());
        return response;
    }
}
