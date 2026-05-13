package com.example.demo.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.demo.model.Invoice;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {
	Optional<Invoice> findByIdAndOrdersCustomerId(Long id, Long customerId);

	List<Invoice> findAllByOrdersCustomerId(Long customerId);
}