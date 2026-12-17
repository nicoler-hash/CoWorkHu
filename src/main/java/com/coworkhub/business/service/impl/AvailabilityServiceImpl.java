package com.coworkhub.business.service.impl;

import com.coworkhub.business.exception.BadRequestException;
import com.coworkhub.business.exception.ResourceNotFoundException;
import com.coworkhub.business.service.AvailabilityService;
import com.coworkhub.persistence.entity.BookingStatus;
import com.coworkhub.persistence.entity.Equipment;
import com.coworkhub.persistence.entity.Room;
import com.coworkhub.persistence.repository.BookingRepository;
import com.coworkhub.persistence.repository.LocationRepository;
import com.coworkhub.persistence.repository.RoomRepository;
import com.coworkhub.presentation.dto.RoomResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AvailabilityServiceImpl implements AvailabilityService {

    static final List<BookingStatus> BLOCKING_STATUSES = List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED);

    private final RoomRepository roomRepository;
    private final LocationRepository locationRepository;
    private final BookingRepository bookingRepository;

    public AvailabilityServiceImpl(RoomRepository roomRepository, LocationRepository locationRepository,
                                   BookingRepository bookingRepository) {
        this.roomRepository = roomRepository;
        this.locationRepository = locationRepository;
        this.bookingRepository = bookingRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<RoomResponse> findAvailableRooms(Long locationId, LocalDate date, LocalTime from, LocalTime to,
                                                 Integer minCapacity, Set<Long> equipmentIds) {
        if (!to.isAfter(from)) {
            throw new BadRequestException("horaFin debe ser posterior a horaInicio");
        }
        if (!locationRepository.existsById(locationId)) {
            throw new ResourceNotFoundException("La sede no existe");
        }
        LocalDateTime start = LocalDateTime.of(date, from);
        LocalDateTime end = LocalDateTime.of(date, to);
        Set<Long> busyRoomIds = new HashSet<>(
                bookingRepository.findBookedRoomIds(locationId, start, end, BLOCKING_STATUSES));
        Set<Long> required = equipmentIds == null ? Set.of() : equipmentIds;

        return roomRepository.findByLocationIdAndActiveTrue(locationId).stream()
                .filter(room -> !busyRoomIds.contains(room.getId()))
                .filter(room -> minCapacity == null || room.getCapacity() >= minCapacity)
                .filter(room -> hasAllEquipment(room, required))
                .map(RoomResponse::from)
                .toList();
    }

    private boolean hasAllEquipment(Room room, Set<Long> required) {
        Set<Long> owned = room.getEquipment().stream().map(Equipment::getId).collect(Collectors.toSet());
        return owned.containsAll(required);
    }
}
