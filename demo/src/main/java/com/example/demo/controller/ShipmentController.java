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

import com.example.demo.model.Orders;
import com.example.demo.model.Shipment;
import com.example.demo.repository.OrdersRepository;
import com.example.demo.repository.ShipmentRepository;
import com.example.demo.security.AuthenticatedUserService;

@RestController
@RequestMapping("/api/shipments")
@PreAuthorize("hasRole('CUSTOMER')")
public class ShipmentController extends BaseController {

    private final ShipmentRepository shipmentRepository;
    private final OrdersRepository ordersRepository;
    private final AuthenticatedUserService authenticatedUserService;

    public ShipmentController(ShipmentRepository shipmentRepository, OrdersRepository ordersRepository,
            AuthenticatedUserService authenticatedUserService) {
        this.shipmentRepository = shipmentRepository;
        this.ordersRepository = ordersRepository;
        this.authenticatedUserService = authenticatedUserService;
    }

    @GetMapping("/{id}")
    public Map<String, Object> getShipment(@PathVariable Long id) {
        Long customerId = authenticatedUserService.getCurrentCustomer().getId();
        Shipment shipment = shipmentRepository.findByIdAndOrdersCustomerId(id, customerId)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Shipment not found"));
        return toShipmentResponse(shipment);
    }

    @GetMapping
    public List<Map<String, Object>> getAllShipments() {
        Long customerId = authenticatedUserService.getCurrentCustomer().getId();
        return shipmentRepository.findAllByOrdersCustomerId(customerId).stream().map(this::toShipmentResponse).toList();
    }

    private Map<String, Object> toShipmentResponse(Shipment shipment) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", shipment.getId());
        response.put("carrierName", shipment.getCarrierName());
        response.put("trackingNumber", shipment.getTrackingNumber());
        response.put("shipmentStatus", shipment.getShipmentStatus());
        response.put("shippedAt", shipment.getShippedAt());
        response.put("deliveredAt", shipment.getDeliveredAt());
        response.put("orderId", shipment.getOrders().getId());
        return response;
    }

}
