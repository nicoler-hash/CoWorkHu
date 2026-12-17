package com.coworkhub.presentation.dto;

import com.coworkhub.persistence.entity.Member;
import com.coworkhub.persistence.entity.MemberStatus;

public record MemberResponse(Long id, String documentNumber, String fullName, String email, MemberStatus status,
                             Long planId, String planName, String username) {

    public static MemberResponse from(Member m) {
        return new MemberResponse(m.getId(), m.getDocumentNumber(), m.getFullName(), m.getEmail(), m.getStatus(),
                m.getPlan().getId(), m.getPlan().getName(),
                m.getUserAccount() == null ? null : m.getUserAccount().getUsername());
    }
}
