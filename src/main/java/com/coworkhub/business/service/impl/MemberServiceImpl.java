package com.coworkhub.business.service.impl;

import com.coworkhub.business.exception.BusinessRuleException;
import com.coworkhub.business.exception.ResourceNotFoundException;
import com.coworkhub.business.service.MemberService;
import com.coworkhub.persistence.entity.Member;
import com.coworkhub.persistence.entity.MemberStatus;
import com.coworkhub.persistence.entity.MembershipPlan;
import com.coworkhub.persistence.entity.Role;
import com.coworkhub.persistence.entity.UserAccount;
import com.coworkhub.persistence.repository.BookingRepository;
import com.coworkhub.persistence.repository.MemberRepository;
import com.coworkhub.persistence.repository.MembershipPlanRepository;
import com.coworkhub.persistence.repository.UserAccountRepository;
import com.coworkhub.presentation.dto.MemberCreateRequest;
import com.coworkhub.presentation.dto.MemberResponse;
import com.coworkhub.presentation.dto.MemberUpdateRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class MemberServiceImpl implements MemberService {

    private final MemberRepository memberRepository;
    private final MembershipPlanRepository planRepository;
    private final UserAccountRepository userAccountRepository;
    private final BookingRepository bookingRepository;
    private final PasswordEncoder passwordEncoder;

    public MemberServiceImpl(MemberRepository memberRepository, MembershipPlanRepository planRepository,
                             UserAccountRepository userAccountRepository, BookingRepository bookingRepository,
                             PasswordEncoder passwordEncoder) {
        this.memberRepository = memberRepository;
        this.planRepository = planRepository;
        this.userAccountRepository = userAccountRepository;
        this.bookingRepository = bookingRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional(readOnly = true)
    public List<MemberResponse> search(String name, MemberStatus status) {
        boolean hasName = name != null && !name.isBlank();
        List<Member> members;
        if (hasName && status != null) {
            members = memberRepository.findByFullNameContainingIgnoreCaseAndStatus(name.trim(), status);
        } else if (hasName) {
            members = memberRepository.findByFullNameContainingIgnoreCase(name.trim());
        } else if (status != null) {
            members = memberRepository.findByStatus(status);
        } else {
            members = memberRepository.findAll();
        }
        return members.stream().map(MemberResponse::from).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public MemberResponse findById(Long id) {
        return MemberResponse.from(getOrThrow(id));
    }

    @Override
    @Transactional
    public MemberResponse create(MemberCreateRequest request) {
        String document = request.documentNumber().trim();
        String email = request.email().trim();
        String username = request.username().trim();
        if (memberRepository.existsByDocumentNumber(document)) {
            throw new BusinessRuleException("RN-11", "Ya existe un miembro con ese documento");
        }
        if (memberRepository.existsByEmail(email)) {
            throw new BusinessRuleException("RN-11", "Ya existe un miembro con ese email");
        }
        if (userAccountRepository.existsByUsername(username)) {
            throw new BusinessRuleException("RN-11", "Ya existe un usuario con ese nombre de usuario");
        }
        MembershipPlan plan = getPlan(request.planId());

        UserAccount account = new UserAccount();
        account.setUsername(username);
        account.setPassword(passwordEncoder.encode(request.password()));
        account.setRole(Role.MEMBER);

        Member member = new Member();
        member.setDocumentNumber(document);
        member.setFullName(request.fullName().trim());
        member.setEmail(email);
        member.setStatus(MemberStatus.ACTIVE);
        member.setPlan(plan);
        member.setUserAccount(account); // saved together with the member (cascade)
        return MemberResponse.from(memberRepository.save(member));
    }

    @Override
    @Transactional
    public MemberResponse update(Long id, MemberUpdateRequest request) {
        Member member = getOrThrow(id);
        String email = request.email().trim();
        if (memberRepository.existsByEmailAndIdNot(email, id)) {
            throw new BusinessRuleException("RN-11", "Ya existe un miembro con ese email");
        }
        member.setFullName(request.fullName().trim());
        member.setEmail(email);
        member.setPlan(getPlan(request.planId()));
        return MemberResponse.from(memberRepository.save(member));
    }

    @Override
    @Transactional
    public MemberResponse suspend(Long id) {
        Member member = getOrThrow(id);
        member.setStatus(MemberStatus.SUSPENDED);
        return MemberResponse.from(memberRepository.save(member));
    }

    @Override
    @Transactional
    public MemberResponse activate(Long id) {
        Member member = getOrThrow(id);
        member.setStatus(MemberStatus.ACTIVE);
        return MemberResponse.from(memberRepository.save(member));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Member member = getOrThrow(id);
        if (bookingRepository.existsByMemberId(id)) {
            throw new BusinessRuleException("RN-12", "No se puede eliminar un miembro que tiene reservas");
        }
        memberRepository.delete(member); // also removes its account (cascade + orphanRemoval)
    }

    private Member getOrThrow(Long id) {
        return memberRepository.findDetailedById(id)
                .orElseThrow(() -> new ResourceNotFoundException("El miembro no existe"));
    }

    private MembershipPlan getPlan(Long planId) {
        return planRepository.findById(planId)
                .orElseThrow(() -> new ResourceNotFoundException("El plan no existe"));
    }
}
