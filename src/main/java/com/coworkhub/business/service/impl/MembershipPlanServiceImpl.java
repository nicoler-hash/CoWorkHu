package com.coworkhub.business.service.impl;

import com.coworkhub.business.exception.BusinessRuleException;
import com.coworkhub.business.exception.ResourceNotFoundException;
import com.coworkhub.business.service.MembershipPlanService;
import com.coworkhub.persistence.entity.MembershipPlan;
import com.coworkhub.persistence.repository.MemberRepository;
import com.coworkhub.persistence.repository.MembershipPlanRepository;
import com.coworkhub.presentation.dto.PlanRequest;
import com.coworkhub.presentation.dto.PlanResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class MembershipPlanServiceImpl implements MembershipPlanService {

    private final MembershipPlanRepository planRepository;
    private final MemberRepository memberRepository;

    public MembershipPlanServiceImpl(MembershipPlanRepository planRepository, MemberRepository memberRepository) {
        this.planRepository = planRepository;
        this.memberRepository = memberRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PlanResponse> findAll() {
        return planRepository.findAll().stream().map(PlanResponse::from).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PlanResponse findById(Long id) {
        return PlanResponse.from(getOrThrow(id));
    }

    @Override
    @Transactional
    public PlanResponse create(PlanRequest request) {
        String name = request.name().trim();
        if (planRepository.existsByName(name)) {
            throw new BusinessRuleException("RN-11", "Ya existe un plan con ese nombre");
        }
        MembershipPlan plan = new MembershipPlan();
        apply(plan, request, name);
        return PlanResponse.from(planRepository.save(plan));
    }

    @Override
    @Transactional
    public PlanResponse update(Long id, PlanRequest request) {
        MembershipPlan plan = getOrThrow(id);
        String name = request.name().trim();
        if (planRepository.existsByNameAndIdNot(name, id)) {
            throw new BusinessRuleException("RN-11", "Ya existe un plan con ese nombre");
        }
        apply(plan, request, name);
        return PlanResponse.from(planRepository.save(plan));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        MembershipPlan plan = getOrThrow(id);
        if (memberRepository.existsByPlanId(id)) {
            throw new BusinessRuleException("RN-12", "No se puede eliminar un plan que tiene miembros");
        }
        planRepository.delete(plan);
    }

    private void apply(MembershipPlan plan, PlanRequest request, String name) {
        plan.setName(name);
        plan.setIncludedHoursPerMonth(request.includedHoursPerMonth());
        plan.setOverageDiscount(request.overageDiscount());
        plan.setMaxActiveBookings(request.maxActiveBookings());
    }

    private MembershipPlan getOrThrow(Long id) {
        return planRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("El plan no existe"));
    }
}
