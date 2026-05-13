package com.example.demo.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.demo.model.Vendor;

public interface VendorRepository extends JpaRepository<Vendor, Long> {
	boolean existsByEmail(String email);

	Optional<Vendor> findByUserId(Long userId);

	Optional<Vendor> findByIdAndUserId(Long id, Long userId);
}