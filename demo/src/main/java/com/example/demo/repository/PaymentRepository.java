package com.example.demo.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.demo.model.Payment;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
	Optional<Payment> findByIdAndOrdersCustomerId(Long id, Long customerId);

	List<Payment> findAllByOrdersCustomerId(Long customerId);
}