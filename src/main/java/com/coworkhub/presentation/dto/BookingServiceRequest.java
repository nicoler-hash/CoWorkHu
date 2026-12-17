package com.coworkhub.presentation.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record BookingServiceRequest(@NotNull Long serviceId, @NotNull @Min(1) Integer quantity) {
}
