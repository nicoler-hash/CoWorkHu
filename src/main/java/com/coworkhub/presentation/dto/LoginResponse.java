package com.coworkhub.presentation.dto;

public record LoginResponse(String token, String type, long expiresInSeconds) {
}
