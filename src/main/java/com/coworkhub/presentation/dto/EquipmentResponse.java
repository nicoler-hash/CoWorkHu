package com.coworkhub.presentation.dto;

import com.coworkhub.persistence.entity.Equipment;

public record EquipmentResponse(Long id, String name) {

    public static EquipmentResponse from(Equipment e) {
        return new EquipmentResponse(e.getId(), e.getName());
    }
}
