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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.model.Invoice;
import com.example.demo.model.Orders;
import com.example.demo.repository.InvoiceRepository;
import com.example.demo.repository.OrdersRepository;
import com.example.demo.security.AuthenticatedUserService;

@RestController
@RequestMapping("/api/invoices")
@PreAuthorize("hasRole('CUSTOMER')")
public class InvoiceController extends BaseController {

    private final InvoiceRepository invoiceRepository;
    private final OrdersRepository ordersRepository;
    private final AuthenticatedUserService authenticatedUserService;

    public InvoiceController(InvoiceRepository invoiceRepository, OrdersRepository ordersRepository,
            AuthenticatedUserService authenticatedUserService) {
        this.invoiceRepository = invoiceRepository;
        this.ordersRepository = ordersRepository;
        this.authenticatedUserService = authenticatedUserService;
    }

    @GetMapping("/{id}")
    public Map<String, Object> getInvoice(@PathVariable Long id) {
        Long customerId = authenticatedUserService.getCurrentCustomer().getId();
        Invoice invoice = invoiceRepository.findByIdAndOrdersCustomerId(id, customerId)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Invoice not found"));
        return toInvoiceResponse(invoice);
    }

    @GetMapping
    public List<Map<String, Object>> getAllInvoices() {
        Long customerId = authenticatedUserService.getCurrentCustomer().getId();
        return invoiceRepository.findAllByOrdersCustomerId(customerId).stream().map(this::toInvoiceResponse).toList();
    }

    private Map<String, Object> toInvoiceResponse(Invoice invoice) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", invoice.getId());
        response.put("invoiceNumber", invoice.getInvoiceNumber());
        response.put("totalAmount", invoice.getTotalAmount());
        response.put("issuedAt", invoice.getIssuedAt());
        response.put("orderId", invoice.getOrders().getId());
        return response;
    }

}
