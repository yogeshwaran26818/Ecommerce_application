package com.example.demo.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.demo.model.Address;

public interface AddressRepository extends JpaRepository<Address, Long> {
	Optional<Address> findByIdAndCustomerId(Long id, Long customerId);

	Optional<Address> findTopByCustomerIdOrderByIdDesc(Long customerId);

	List<Address> findAllByCustomerId(Long customerId);

	boolean existsByCustomerId(Long customerId);
}