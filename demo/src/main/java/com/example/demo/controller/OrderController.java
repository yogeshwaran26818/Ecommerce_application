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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.model.Address;
import com.example.demo.model.Customer;
import com.example.demo.model.Orders;
import com.example.demo.repository.AddressRepository;
import com.example.demo.repository.OrdersRepository;
import com.example.demo.security.AuthenticatedUserService;

@RestController
@RequestMapping("/api/orders")
@PreAuthorize("hasRole('CUSTOMER')")
public class OrderController extends BaseController {

    private final OrdersRepository ordersRepository;
    private final AddressRepository addressRepository;
    private final AuthenticatedUserService authenticatedUserService;

    public OrderController(OrdersRepository ordersRepository, AddressRepository addressRepository,
            AuthenticatedUserService authenticatedUserService) {
        this.ordersRepository = ordersRepository;
        this.addressRepository = addressRepository;
        this.authenticatedUserService = authenticatedUserService;
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> createOrder(@Valid @RequestBody OrderRequest request) {
        Customer customer = authenticatedUserService.getCurrentCustomer();

        if (!customer.getId().equals(request.customerId())) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.FORBIDDEN,
                    "You can only create orders for your own customer profile");
        }

        Address address = addressRepository.findByIdAndCustomerId(request.addressId(), customer.getId())
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Address not found"));

        Orders orders = new Orders();
        orders.setOrderNumber(request.orderNumber());
        orders.setOrderStatus(request.orderStatus());
        orders.setTotalAmount(request.totalAmount());
        orders.setPlacedAt(request.placedAt() != null ? request.placedAt() : LocalDateTime.now());
        orders.setCustomer(customer);
        orders.setAddress(address);

        Orders saved = ordersRepository.save(orders);
        return ResponseEntity.status(HttpStatus.CREATED).body(toOrdersResponse(saved));
    }

    @GetMapping("/{id}")
    public Map<String, Object> getOrder(@PathVariable Long id) {
        Customer customer = authenticatedUserService.getCurrentCustomer();
        Orders orders = ordersRepository.findByIdAndCustomerId(id, customer.getId())
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Orders not found"));
        return toOrdersResponse(orders);
    }

    @GetMapping
    public List<Map<String, Object>> getAllOrders() {
        Customer customer = authenticatedUserService.getCurrentCustomer();
        return ordersRepository.findAllByCustomerId(customer.getId()).stream().map(this::toOrdersResponse).toList();
    }

    private Map<String, Object> toOrdersResponse(Orders orders) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", orders.getId());
        response.put("orderNumber", orders.getOrderNumber());
        response.put("orderStatus", orders.getOrderStatus());
        response.put("totalAmount", orders.getTotalAmount());
        response.put("placedAt", orders.getPlacedAt());
        response.put("customerId", orders.getCustomer().getId());
        response.put("addressId", orders.getAddress().getId());
        return response;
    }

        public record OrderRequest(
            @NotBlank(message = "Order number is required") String orderNumber,
            @NotBlank(message = "Order status is required") String orderStatus,
            @NotNull(message = "Total amount is required") @Positive(message = "Total amount must be positive") BigDecimal totalAmount,
            LocalDateTime placedAt,
            @NotNull(message = "Customer id is required") @Positive(message = "Customer id must be positive") Long customerId,
            @NotNull(message = "Address id is required") @Positive(message = "Address id must be positive") Long addressId) {
    }
}
