package com.coworkhub.presentation.dto;

import com.coworkhub.persistence.entity.BookingItem;

import java.math.BigDecimal;

public record BookingItemResponse(Long id, Long serviceId, String serviceName, Integer quantity,
                                  BigDecimal appliedUnitPrice, BigDecimal subtotal) {

    public static BookingItemResponse from(BookingItem i) {
        return new BookingItemResponse(i.getId(), i.getAdditionalService().getId(),
                i.getAdditionalService().getName(), i.getQuantity(), i.getAppliedUnitPrice(),
                i.getAppliedUnitPrice().multiply(BigDecimal.valueOf(i.getQuantity())));
    }
}
