package com.coworkhub.business.service;

import com.coworkhub.presentation.dto.PlanRequest;
import com.coworkhub.presentation.dto.PlanResponse;

import java.util.List;

public interface MembershipPlanService {

    List<PlanResponse> findAll();

    PlanResponse findById(Long id);

    PlanResponse create(PlanRequest request);

    PlanResponse update(Long id, PlanRequest request);

    void delete(Long id);
}
