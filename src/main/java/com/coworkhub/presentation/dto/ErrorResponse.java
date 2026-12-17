package com.coworkhub.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Clock;
import java.time.temporal.ChronoUnit;

/**
 * Single error body of the API. Component names (error, codigo, timestamp) are fixed by the
 * API contract of the requirements document.
 */
@Schema(description = "Cuerpo de error único de la API")
public record ErrorResponse(
        @Schema(example = "La sala ya está reservada en ese horario") String error,
        @Schema(example = "RN-01") String codigo,
        @Schema(example = "2030-06-03T13:00:00Z") String timestamp) {

    public static ErrorResponse of(String code, String message, Clock utcClock) {
        return new ErrorResponse(message, code, utcClock.instant().truncatedTo(ChronoUnit.SECONDS).toString());
    }
}
