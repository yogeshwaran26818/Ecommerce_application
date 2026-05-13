package com.example.demo.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.demo.model.CartItem;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {
	Optional<CartItem> findByIdAndCartCustomerId(Long id, Long customerId);

	Optional<CartItem> findByCartIdAndProductIdAndCartCustomerId(Long cartId, Long productId, Long customerId);

	List<CartItem> findAllByCartIdAndCartCustomerId(Long cartId, Long customerId);

	List<CartItem> findAllByCartCustomerId(Long customerId);
}