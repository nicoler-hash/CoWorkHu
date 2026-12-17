package com.coworkhub.presentation.dto;

import com.coworkhub.persistence.entity.Room;
import com.coworkhub.persistence.entity.RoomType;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

public record RoomResponse(Long id, String name, RoomType type, Integer capacity, BigDecimal hourlyRate,
                           boolean active, Long locationId, String locationName,
                           List<EquipmentResponse> equipment) {

    public static RoomResponse from(Room r) {
        List<EquipmentResponse> equipment = r.getEquipment().stream()
                .map(EquipmentResponse::from)
                .sorted(Comparator.comparing(EquipmentResponse::id))
                .toList();
        return new RoomResponse(r.getId(), r.getName(), r.getType(), r.getCapacity(), r.getHourlyRate(),
                r.isActive(), r.getLocation().getId(), r.getLocation().getName(), equipment);
    }
}
