package com.example.demo.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.demo.model.RazorpayPayment;

public interface RazorpayPaymentRepository extends JpaRepository<RazorpayPayment, Long> {

	Optional<RazorpayPayment> findByRazorpayOrderId(String razorpayOrderId);

	Optional<RazorpayPayment> findByRazorpayPaymentIdExternal(String razorpayPaymentId);
}
