package com.coworkhub.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;
import java.util.List;

public record BookingRequest(
        @Schema(description = "Obligatorio para ADMIN y RECEPTIONIST. Un MEMBER reserva siempre a su nombre.",
                example = "2") Long memberId,
        @NotNull @Schema(example = "1") Long roomId,
        @NotNull @Schema(example = "2030-06-10T10:00:00") LocalDateTime startTime,
        @NotNull @Schema(example = "2030-06-10T12:00:00") LocalDateTime endTime,
        @NotNull @Min(1) @Schema(example = "6") Integer attendees,
        @Valid List<BookingServiceRequest> services) {
}
