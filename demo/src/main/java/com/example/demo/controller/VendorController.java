package com.example.demo.controller;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.model.Vendor;
import com.example.demo.repository.UserRepository;
import com.example.demo.repository.VendorRepository;
import com.example.demo.security.AuthenticatedUserService;

@RestController
@RequestMapping("/api/vendors")
@PreAuthorize("hasRole('VENDOR')")
public class VendorController extends BaseController {

    private final VendorRepository vendorRepository;
    private final UserRepository userRepository;
    private final AuthenticatedUserService authenticatedUserService;

    public VendorController(VendorRepository vendorRepository, UserRepository userRepository,
            AuthenticatedUserService authenticatedUserService) {
        this.vendorRepository = vendorRepository;
        this.userRepository = userRepository;
        this.authenticatedUserService = authenticatedUserService;
    }

    @GetMapping("/{id}")
    public Map<String, Object> getVendor(@PathVariable Long id) {
        Long userId = authenticatedUserService.getCurrentPrincipal().userId();
        Vendor vendor = vendorRepository.findByIdAndUserId(id, userId)
            .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND,
                "Vendor not found"));
        return toVendorResponse(vendor);
    }

    private Map<String, Object> toVendorResponse(Vendor vendor) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", vendor.getId());
        response.put("vendorName", vendor.getVendorName());
        response.put("email", vendor.getEmail());
        response.put("phoneNumber", vendor.getPhoneNumber());
        response.put("gstNumber", vendor.getGstNumber());
        response.put("createdAt", vendor.getCreatedAt());
        return response;
    }

}
