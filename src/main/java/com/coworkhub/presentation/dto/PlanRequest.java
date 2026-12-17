package com.coworkhub.presentation.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record PlanRequest(
        @NotBlank @Size(max = 100) String name,
        @NotNull @Min(0) Integer includedHoursPerMonth,
        @NotNull @DecimalMin("0.0") @DecimalMax("100.0") BigDecimal overageDiscount,
        @NotNull @Min(1) Integer maxActiveBookings) {
}
