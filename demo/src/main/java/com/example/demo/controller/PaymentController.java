package com.example.demo.controller;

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

import com.example.demo.model.Payment;
import com.example.demo.repository.PaymentRepository;
import com.example.demo.security.AuthenticatedUserService;
import com.example.demo.service.PaymentService;
import com.example.demo.service.PaymentService.CreateOrderResponse;
import com.example.demo.service.PaymentService.VerifyPaymentResponse;

@RestController
@RequestMapping("/api/payments")
@PreAuthorize("hasRole('CUSTOMER')")
public class PaymentController extends BaseController {

    private final PaymentRepository paymentRepository;
    private final PaymentService paymentService;
    private final AuthenticatedUserService authenticatedUserService;

    public PaymentController(PaymentRepository paymentRepository,
            PaymentService paymentService, AuthenticatedUserService authenticatedUserService) {
        this.paymentRepository = paymentRepository;
        this.paymentService = paymentService;
        this.authenticatedUserService = authenticatedUserService;
    }

    @GetMapping("/{id}")
    public Map<String, Object> getPayment(@PathVariable Long id) {
        Long customerId = authenticatedUserService.getCurrentCustomer().getId();
        Payment payment = paymentRepository.findByIdAndOrdersCustomerId(id, customerId)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Payment not found"));
        return toPaymentResponse(payment);
    }

    @GetMapping
    public List<Map<String, Object>> getAllPayments() {
        Long customerId = authenticatedUserService.getCurrentCustomer().getId();
        return paymentRepository.findAllByOrdersCustomerId(customerId).stream().map(this::toPaymentResponse).toList();
    }

    private Map<String, Object> toPaymentResponse(Payment payment) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", payment.getId());
        response.put("paymentMethod", payment.getPaymentMethod());
        response.put("paymentStatus", payment.getPaymentStatus());
        response.put("amount", payment.getAmount());
        response.put("paidAt", payment.getPaidAt());
        response.put("orderId", payment.getOrders().getId());
        return response;
    }

    // Razorpay Cart Payment Endpoints
    @PostMapping("/razorpay/create-order")
    public ResponseEntity<Map<String, Object>> createPaymentOrder(@Valid @RequestBody CreateOrderRequest request) {
        Long customerId = authenticatedUserService.getCurrentCustomer().getId();

        PaymentService.AddressInput addressInput = request.address() == null
            ? null
            : new PaymentService.AddressInput(
                request.address().addressLineOne(),
                request.address().addressLineTwo(),
                request.address().city(),
                request.address().state(),
                request.address().postalCode(),
                request.address().country(),
                request.address().addressType());

        CreateOrderResponse response = paymentService.createOrder(request.cartId(), customerId, addressInput);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("orderId", response.orderId());
        result.put("amount", response.amount());
        result.put("currency", response.currency());

        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    @PostMapping("/razorpay/verify")
    public ResponseEntity<Map<String, Object>> verifyPayment(@Valid @RequestBody VerifyPaymentRequest request) {
        VerifyPaymentResponse response = paymentService.verifyPayment(request.razorpayOrderId(),
                request.razorpayPaymentId(), request.razorpaySignature());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", response.success());
        result.put("message", response.message());
        result.put("paymentDone", response.paymentDone());

        return ResponseEntity.ok(result);
    }

    public record CreateOrderRequest(
            @NotNull(message = "Cart id is required") @Positive(message = "Cart id must be positive") Long cartId,
            @Valid CreateOrderAddressRequest address) {
        }

        public record CreateOrderAddressRequest(
            @NotBlank(message = "Address line one is required") String addressLineOne,
            String addressLineTwo,
            @NotBlank(message = "City is required") String city,
            @NotBlank(message = "State is required") String state,
            @NotBlank(message = "Postal code is required") String postalCode,
            @NotBlank(message = "Country is required") String country,
            @NotBlank(message = "Address type is required") String addressType) {
    }

    public record VerifyPaymentRequest(
            @NotNull(message = "Razorpay order id is required") String razorpayOrderId,
            @NotNull(message = "Razorpay payment id is required") String razorpayPaymentId,
            @NotNull(message = "Razorpay signature is required") String razorpaySignature) {
    }
}
