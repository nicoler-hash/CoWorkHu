package com.coworkhub.business.service;

import com.coworkhub.presentation.dto.RoomResponse;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

public interface AvailabilityService {

    /** RF-03: free rooms of a location for a date and time range. */
    List<RoomResponse> findAvailableRooms(Long locationId, LocalDate date, LocalTime from, LocalTime to,
                                          Integer minCapacity, Set<Long> equipmentIds);
}
