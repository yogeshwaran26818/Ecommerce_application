package com.example.demo.controller;

import java.math.BigDecimal;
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
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.model.Category;
import com.example.demo.model.Product;
import com.example.demo.model.Vendor;
import com.example.demo.repository.CategoryRepository;
import com.example.demo.repository.ProductRepository;
import com.example.demo.security.AuthenticatedUserService;

/**
 * Products endpoints (Amazon-style).
 * GET endpoints: PUBLIC or authenticated users can browse
 * POST endpoint: VENDOR only (with vendorId ownership check, categoryId existence check)
 */
@RestController
@RequestMapping("/api/products")
public class ProductController extends BaseController {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final AuthenticatedUserService authenticatedUserService;

    public ProductController(ProductRepository productRepository,
            CategoryRepository categoryRepository, AuthenticatedUserService authenticatedUserService) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.authenticatedUserService = authenticatedUserService;
    }

    @PostMapping
    @PreAuthorize("hasRole('VENDOR')")
    public ResponseEntity<Map<String, Object>> createProduct(@Valid @RequestBody ProductRequest request) {
        Vendor vendor = authenticatedUserService.getCurrentVendor();
        if (!vendor.getId().equals(request.vendorId())) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.FORBIDDEN,
                    "You can only create products for your own vendor profile");
        }
        Category category = findById(categoryRepository, request.categoryId(), "Category");

        Product product = new Product();
        product.setProductName(request.productName());
        product.setDescription(request.description());
        product.setProductImage(request.productImage());
        product.setPrice(request.price());
        product.setStockQuantity(request.stockQuantity());
        product.setCreatedAt(request.createdAt() != null ? request.createdAt() : LocalDateTime.now());
        product.setVendor(vendor);
        product.setCategory(category);

        Product saved = productRepository.save(product);
        return ResponseEntity.status(HttpStatus.CREATED).body(toProductResponse(saved));
    }

    /**
     * GET /api/products (PUBLIC or authenticated)
     * Browse all products (public catalog).
     */
    @GetMapping
    public ResponseEntity<List<Map<String, Object>>> getAllProducts() {
        List<Map<String, Object>> products = productRepository.findAll().stream()
                .map(this::toProductResponse)
                .toList();
        return ResponseEntity.ok(products);
    }

    /**
     * GET /api/products/{id} (PUBLIC or authenticated)
     * Get one product by ID (public).
     */
    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> getProduct(@PathVariable Long id) {
        Product product = findById(productRepository, id, "Product");
        return ResponseEntity.ok(toProductResponse(product));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('VENDOR')")
    @Transactional
    public ResponseEntity<Map<String, Object>> updateProduct(
            @PathVariable Long id,
            @Valid @RequestBody ProductUpdateRequest request) {
        Vendor vendor = authenticatedUserService.getCurrentVendor();
        Product product = findById(productRepository, id, "Product");

        if (!product.getVendor().getId().equals(vendor.getId())) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.FORBIDDEN,
                    "You can only update your own products");
        }

        Category category = findById(categoryRepository, request.categoryId(), "Category");

        product.setProductName(request.productName());
        product.setDescription(request.description());
        if (request.productImage() != null && !request.productImage().isBlank()) {
            product.setProductImage(request.productImage());
        }
        product.setPrice(request.price());
        product.setStockQuantity(request.stockQuantity());
        product.setCategory(category);

        Product updated = productRepository.save(product);
        return ResponseEntity.ok(toProductResponse(updated));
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
        response.put("vendorId", product.getVendor().getId());
        response.put("categoryId", product.getCategory().getId());
        return response;
    }

    public record ProductRequest(
            @NotBlank(message = "Product name is required") String productName,
            @NotBlank(message = "Description is required") String description,
            String productImage,
            @NotNull(message = "Price is required") @Positive(message = "Price must be positive") BigDecimal price,
            @NotNull(message = "Stock quantity is required") @Positive(message = "Stock quantity must be positive") Integer stockQuantity,
            LocalDateTime createdAt,
            @NotNull(message = "Vendor id is required") @Positive(message = "Vendor id must be positive") Long vendorId,
            @NotNull(message = "Category id is required") @Positive(message = "Category id must be positive") Long categoryId) {
    }

        public record ProductUpdateRequest(
            @NotBlank(message = "Product name is required") String productName,
            @NotBlank(message = "Description is required") String description,
            String productImage,
            @NotNull(message = "Price is required") @Positive(message = "Price must be positive") BigDecimal price,
            @NotNull(message = "Stock quantity is required") @Positive(message = "Stock quantity must be positive") Integer stockQuantity,
            @NotNull(message = "Category id is required") @Positive(message = "Category id must be positive") Long categoryId) {
        }
}

