package com.coworkhub.presentation.dto;

import java.math.BigDecimal;

/** Monthly consumption of a member: included, used, remaining and overage hours. */
public record ConsumptionResponse(Long memberId, String month, BigDecimal includedHours, BigDecimal usedHours,
                                  BigDecimal remainingHours, BigDecimal overageHours) {
}
