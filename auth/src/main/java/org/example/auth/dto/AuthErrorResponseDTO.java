package org.example.auth.dto;

public record AuthErrorResponseDTO(int status, String message, long timestamp) {}
