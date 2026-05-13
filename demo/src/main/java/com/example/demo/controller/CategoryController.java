package com.example.demo.controller;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.model.Category;
import com.example.demo.repository.CategoryRepository;
import com.example.demo.repository.ProductRepository;

/**
 * Categories endpoints (Amazon-style).
 * GET endpoints: Open to authenticated users (CUSTOMER + VENDOR)
 * POST endpoint: VENDOR only
 */
@RestController
@RequestMapping("/api/categories")
public class CategoryController extends BaseController {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    public CategoryController(CategoryRepository categoryRepository, ProductRepository productRepository) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
    }

    @PostMapping
    @PreAuthorize("hasRole('VENDOR')")
    public ResponseEntity<Map<String, Object>> createCategory(@Valid @RequestBody CategoryRequest request) {
        Category category = new Category();
        category.setCategoryName(request.categoryName());

        Category saved = categoryRepository.save(category);
        return ResponseEntity.status(HttpStatus.CREATED).body(toCategoryResponse(saved));
    }

    /**
     * GET /api/categories (authenticated users can browse)
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('CUSTOMER', 'VENDOR')")
    public ResponseEntity<List<Map<String, Object>>> getAllCategories() {
        List<Map<String, Object>> categories = categoryRepository.findAll().stream()
                .map(this::toCategoryResponse)
                .toList();
        return ResponseEntity.ok(categories);
    }

    /**
     * GET /api/categories/{id} (authenticated users can view)
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'VENDOR')")
    public ResponseEntity<Map<String, Object>> getCategory(@PathVariable Long id) {
        Category category = findById(categoryRepository, id, "Category");
        return ResponseEntity.ok(toCategoryResponse(category));
    }

    /**
     * GET /api/categories/{id}/products
     * Browse products in a specific category
     */
    @GetMapping("/{id}/products")
    public ResponseEntity<List<Map<String, Object>>> getProductsByCategory(@PathVariable Long id) {
        // Verify category exists
        findById(categoryRepository, id, "Category");
        List<Map<String, Object>> products = productRepository.findAll().stream()
            .filter(product -> product.getCategory().getId().equals(id))
                .map(this::toProductResponse)
                .toList();
        return ResponseEntity.ok(products);
    }

    private Map<String, Object> toCategoryResponse(Category category) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", category.getId());
        response.put("categoryName", category.getCategoryName());
        return response;
    }

    private Map<String, Object> toProductResponse(com.example.demo.model.Product product) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", product.getId());
        response.put("productName", product.getProductName());
        response.put("description", product.getDescription());
        response.put("productImage", product.getProductImage());
        response.put("price", product.getPrice());
        response.put("stockQuantity", product.getStockQuantity());
        response.put("vendorId", product.getVendor().getId());
        return response;
    }

    public record CategoryRequest(@NotBlank(message = "Category name is required") String categoryName) {
    }
}

