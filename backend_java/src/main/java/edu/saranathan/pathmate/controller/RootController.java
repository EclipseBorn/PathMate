package edu.saranathan.pathmate.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class RootController {

    @GetMapping("/")
    public Map<String, Object> root() {
        return Map.of(
                "message", "Welcome to the PathMate SCE Freshers Portal API Service",
                "status", "Operational",
                "version", "1.0.0",
                "runtime", "Java 21 / Spring Boot 3"
        );
    }
}
