package com.example.demo.controller;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.model.OrderItem;
import com.example.demo.repository.OrderItemRepository;
import com.example.demo.repository.OrdersRepository;
import com.example.demo.security.AuthenticatedUserService;

/**
 * Order Items nested under /api/orders/{orderId}/items (Amazon-style nesting).
 */
@RestController
@RequestMapping("/api/orders/{orderId}/items")
@PreAuthorize("hasRole('CUSTOMER')")
public class OrderItemNestedController extends BaseController {

    private final OrderItemRepository orderItemRepository;
    private final OrdersRepository ordersRepository;
    private final AuthenticatedUserService authenticatedUserService;

    public OrderItemNestedController(OrderItemRepository orderItemRepository, OrdersRepository ordersRepository,
            AuthenticatedUserService authenticatedUserService) {
        this.orderItemRepository = orderItemRepository;
        this.ordersRepository = ordersRepository;
        this.authenticatedUserService = authenticatedUserService;
    }

    @GetMapping
    public ResponseEntity<List<Map<String, Object>>> getAllOrderItems(@PathVariable Long orderId) {
        Long customerId = authenticatedUserService.getCurrentCustomer().getId();
        ordersRepository.findByIdAndCustomerId(orderId, customerId)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Orders not found"));
        List<Map<String, Object>> items = orderItemRepository.findAllByOrdersCustomerId(customerId).stream()
            .filter(item -> item.getOrders().getId().equals(orderId))
                .map(this::toOrderItemResponse).toList();
        return ResponseEntity.ok(items);
    }

    @GetMapping("/{itemId}")
    public ResponseEntity<Map<String, Object>> getOrderItem(
            @PathVariable Long orderId,
            @PathVariable Long itemId) {
        Long customerId = authenticatedUserService.getCurrentCustomer().getId();
        OrderItem orderItem = orderItemRepository.findByIdAndOrdersCustomerId(itemId, customerId)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND,
                        "OrderItem not found"));
        return ResponseEntity.ok(toOrderItemResponse(orderItem));
    }

    private Map<String, Object> toOrderItemResponse(OrderItem orderItem) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", orderItem.getId());
        response.put("quantity", orderItem.getQuantity());
        response.put("unitPrice", orderItem.getUnitPrice());
        response.put("lineTotal", orderItem.getLineTotal());
        response.put("orderId", orderItem.getOrders().getId());
        response.put("productId", orderItem.getProduct().getId());
        return response;
    }
}
