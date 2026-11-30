package com.hhs.autofill_application.common;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/health")
public class HealthCheck {
    @GetMapping
    public String health() {
        return "OK: " + java.time.LocalDateTime.now();
    }
}
