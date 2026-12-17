package com.coworkhub.presentation.dto;

import com.coworkhub.persistence.entity.MembershipPlan;

import java.math.BigDecimal;

public record PlanResponse(Long id, String name, Integer includedHoursPerMonth, BigDecimal overageDiscount,
                           Integer maxActiveBookings) {

    public static PlanResponse from(MembershipPlan p) {
        return new PlanResponse(p.getId(), p.getName(), p.getIncludedHoursPerMonth(), p.getOverageDiscount(),
                p.getMaxActiveBookings());
    }
}
