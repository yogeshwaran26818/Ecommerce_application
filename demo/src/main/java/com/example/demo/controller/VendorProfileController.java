package com.example.demo.controller;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.dto.VendorProfileRequest;
import com.example.demo.dto.VendorProfileResponse;
import com.example.demo.model.Product;
import com.example.demo.model.Vendor;
import com.example.demo.repository.ProductRepository;
import com.example.demo.repository.VendorRepository;
import com.example.demo.security.AuthenticatedUserService;

import jakarta.validation.Valid;

/**
 * Vendor Profile endpoints (updated for Amazon-style REST).
 * Phase 2 of registration: Complete profile after initial account creation.
 */
@RestController
@RequestMapping("/api/profile/vendor")
@PreAuthorize("hasRole('VENDOR')")
public class VendorProfileController extends BaseController {

    private final VendorRepository vendorRepository;
    private final ProductRepository productRepository;
    private final AuthenticatedUserService authenticatedUserService;

    public VendorProfileController(VendorRepository vendorRepository, ProductRepository productRepository,
            AuthenticatedUserService authenticatedUserService) {
        this.vendorRepository = vendorRepository;
        this.productRepository = productRepository;
        this.authenticatedUserService = authenticatedUserService;
    }

    /**
     * PUT /api/profile/vendor
     * Complete vendor profile after registration (Phase 2).
     */
    @PutMapping
    public ResponseEntity<VendorProfileResponse> updateProfile(@Valid @RequestBody VendorProfileRequest request) {
        Vendor vendor = authenticatedUserService.getCurrentVendor();
        
        vendor.setVendorName(request.vendorName());
        vendor.setPhoneNumber(request.phoneNumber());
        vendor.setGstNumber(request.gstNumber());

        Vendor updated = vendorRepository.save(vendor);
        return ResponseEntity.ok(toProfileResponse(updated));
    }

    /**
     * GET /api/profile/vendor
     * Get own vendor profile.
     */
    @GetMapping
    public ResponseEntity<VendorProfileResponse> getProfile() {
        Vendor vendor = authenticatedUserService.getCurrentVendor();
        return ResponseEntity.ok(toProfileResponse(vendor));
    }

    /**
     * GET /api/profile/vendor/products
     * Get own vendor's products (scoped to authenticated vendor).
     */
    @GetMapping("/products")
    public ResponseEntity<List<Map<String, Object>>> getOwnProducts() {
        Long vendorId = authenticatedUserService.getCurrentVendor().getId();
        List<Map<String, Object>> products = productRepository.findAllByVendorId(vendorId).stream()
                .map(this::toProductResponse)
                .toList();
        return ResponseEntity.ok(products);
    }

    /**
     * DELETE /api/profile/vendor
     * Delete own vendor profile.
     */
    @DeleteMapping
    public ResponseEntity<Void> deleteProfile() {
        Vendor vendor = authenticatedUserService.getCurrentVendor();
        vendorRepository.delete(vendor);
        return ResponseEntity.noContent().build();
    }

    private VendorProfileResponse toProfileResponse(Vendor vendor) {
        return new VendorProfileResponse(
                vendor.getId(),
                vendor.getVendorName(),
                vendor.getEmail(),
                vendor.getPhoneNumber(),
                vendor.getGstNumber(),
                vendor.getCreatedAt()
        );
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
