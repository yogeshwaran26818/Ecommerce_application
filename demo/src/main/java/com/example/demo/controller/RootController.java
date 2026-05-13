package com.example.demo.controller;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Root endpoint kept public so OWASP ZAP and browsers can verify the API is alive
 * without requiring authentication or hitting a static-resource fallback.
 */
@RestController
public class RootController {

    @GetMapping("/")
    public ResponseEntity<Map<String, String>> root() {
        return ResponseEntity.ok(Map.of("message", "API is running"));
    }

    @GetMapping("/api")
    public ResponseEntity<Map<String, String>> apiRoot() {
        return ResponseEntity.ok(Map.of("message", "API base path is running"));
    }
}
