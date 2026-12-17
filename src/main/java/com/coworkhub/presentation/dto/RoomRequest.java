package com.coworkhub.presentation.dto;

import com.coworkhub.persistence.entity.RoomType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.Set;

public record RoomRequest(
        @NotBlank @Size(max = 100) String name,
        @NotNull RoomType type,
        @NotNull @Min(1) Integer capacity,
        @NotNull @DecimalMin(value = "0.0", inclusive = false) BigDecimal hourlyRate,
        Boolean active,
        @NotNull Long locationId,
        Set<Long> equipmentIds) {
}
