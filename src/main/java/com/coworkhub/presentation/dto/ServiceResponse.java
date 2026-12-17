package com.coworkhub.presentation.dto;

import com.coworkhub.persistence.entity.AdditionalService;

import java.math.BigDecimal;

public record ServiceResponse(Long id, String name, BigDecimal unitPrice) {

    public static ServiceResponse from(AdditionalService s) {
        return new ServiceResponse(s.getId(), s.getName(), s.getUnitPrice());
    }
}
