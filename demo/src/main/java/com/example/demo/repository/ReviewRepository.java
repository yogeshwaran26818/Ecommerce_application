package com.example.demo.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.demo.model.Review;

public interface ReviewRepository extends JpaRepository<Review, Long> {
	Optional<Review> findByIdAndCustomerId(Long id, Long customerId);

	List<Review> findAllByCustomerId(Long customerId);

	List<Review> findAllByProductId(Long productId);

	List<Review> findAllByProductVendorId(Long vendorId);
}