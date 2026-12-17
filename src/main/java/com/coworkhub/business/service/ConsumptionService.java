package com.coworkhub.business.service;

import com.coworkhub.presentation.dto.ConsumptionResponse;

import java.math.BigDecimal;
import java.time.YearMonth;

public interface ConsumptionService {

    /** RF-10: included, used, remaining and overage hours of a member in a month. */
    ConsumptionResponse getConsumption(Long memberId, YearMonth month);

    /** Hours already consumed by a member in a month (used by the cost calculation of RN-07). */
    BigDecimal usedHours(Long memberId, YearMonth month);
}
