package com.coworkhub.business.service;

import com.coworkhub.persistence.entity.MemberStatus;
import com.coworkhub.presentation.dto.MemberCreateRequest;
import com.coworkhub.presentation.dto.MemberResponse;
import com.coworkhub.presentation.dto.MemberUpdateRequest;

import java.util.List;

public interface MemberService {

    List<MemberResponse> search(String name, MemberStatus status);

    MemberResponse findById(Long id);

    MemberResponse create(MemberCreateRequest request);

    MemberResponse update(Long id, MemberUpdateRequest request);

    MemberResponse suspend(Long id);

    MemberResponse activate(Long id);

    void delete(Long id);
}
