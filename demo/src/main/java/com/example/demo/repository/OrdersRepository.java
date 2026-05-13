package com.example.demo.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.demo.model.Orders;

public interface OrdersRepository extends JpaRepository<Orders, Long> {
	Optional<Orders> findByIdAndCustomerId(Long id, Long customerId);

	List<Orders> findAllByCustomerId(Long customerId);
}