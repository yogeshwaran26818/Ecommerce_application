package com.example.demo.controller;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.model.Customer;
import com.example.demo.repository.CustomerRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.security.AuthenticatedUserService;

@RestController
@RequestMapping("/api/customers")
@PreAuthorize("hasRole('CUSTOMER')")
public class CustomerController extends BaseController {

    private final CustomerRepository customerRepository;
    private final UserRepository userRepository;
    private final AuthenticatedUserService authenticatedUserService;

    public CustomerController(CustomerRepository customerRepository, UserRepository userRepository,
            AuthenticatedUserService authenticatedUserService) {
        this.customerRepository = customerRepository;
        this.userRepository = userRepository;
        this.authenticatedUserService = authenticatedUserService;
    }

    @GetMapping("/{id}")
    public Map<String, Object> getCustomer(@PathVariable Long id) {
        Long userId = authenticatedUserService.getCurrentPrincipal().userId();
        Customer customer = customerRepository.findByIdAndUserId(id, userId)
            .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND,
                "Customer not found"));
        return toCustomerResponse(customer);
    }

    private Map<String, Object> toCustomerResponse(Customer customer) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", customer.getId());
        response.put("name", customer.getName());
        response.put("email", customer.getEmail());
        response.put("phoneNumber", customer.getPhoneNumber());
        response.put("createdAt", customer.getCreatedAt());
        return response;
    }

}
