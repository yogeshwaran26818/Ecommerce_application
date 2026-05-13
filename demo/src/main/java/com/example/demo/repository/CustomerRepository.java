package com.example.demo.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.demo.model.Customer;

public interface CustomerRepository extends JpaRepository<Customer, Long> {
	boolean existsByEmail(String email);

	Optional<Customer> findByUserId(Long userId);

	Optional<Customer> findByIdAndUserId(Long id, Long userId);
}