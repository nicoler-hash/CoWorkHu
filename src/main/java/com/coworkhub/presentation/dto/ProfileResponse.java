package com.coworkhub.presentation.dto;

/** Component names (usuario, rol, miembroId) are fixed by the API contract (RF-14). */
public record ProfileResponse(String usuario, String rol, Long miembroId) {
}
