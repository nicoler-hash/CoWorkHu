package com.coworkhub.business.service.impl;

import com.coworkhub.business.exception.BusinessRuleException;
import com.coworkhub.business.exception.ResourceNotFoundException;
import com.coworkhub.business.service.RoomService;
import com.coworkhub.persistence.entity.Equipment;
import com.coworkhub.persistence.entity.Location;
import com.coworkhub.persistence.entity.Room;
import com.coworkhub.persistence.repository.BookingRepository;
import com.coworkhub.persistence.repository.EquipmentRepository;
import com.coworkhub.persistence.repository.LocationRepository;
import com.coworkhub.persistence.repository.RoomRepository;
import com.coworkhub.presentation.dto.RoomRequest;
import com.coworkhub.presentation.dto.RoomResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class RoomServiceImpl implements RoomService {

    private final RoomRepository roomRepository;
    private final LocationRepository locationRepository;
    private final EquipmentRepository equipmentRepository;
    private final BookingRepository bookingRepository;

    public RoomServiceImpl(RoomRepository roomRepository, LocationRepository locationRepository,
                           EquipmentRepository equipmentRepository, BookingRepository bookingRepository) {
        this.roomRepository = roomRepository;
        this.locationRepository = locationRepository;
        this.equipmentRepository = equipmentRepository;
        this.bookingRepository = bookingRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<RoomResponse> findAll(Long locationId) {
        List<Room> rooms = locationId == null ? roomRepository.findAll() : roomRepository.findByLocationId(locationId);
        return rooms.stream().map(RoomResponse::from).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public RoomResponse findById(Long id) {
        return RoomResponse.from(getDetailedOrThrow(id));
    }

    @Override
    @Transactional
    public RoomResponse create(RoomRequest request) {
        Location location = getLocation(request.locationId());
        String name = request.name().trim();
        if (roomRepository.existsByLocationIdAndName(location.getId(), name)) {
            throw new BusinessRuleException("RN-11", "Ya existe una sala con ese nombre en la sede");
        }
        Room room = new Room();
        apply(room, request, location, name);
        return RoomResponse.from(roomRepository.save(room));
    }

    @Override
    @Transactional
    public RoomResponse update(Long id, RoomRequest request) {
        Room room = getDetailedOrThrow(id);
        Location location = getLocation(request.locationId());
        String name = request.name().trim();
        if (roomRepository.existsByLocationIdAndNameAndIdNot(location.getId(), name, id)) {
            throw new BusinessRuleException("RN-11", "Ya existe una sala con ese nombre en la sede");
        }
        apply(room, request, location, name);
        return RoomResponse.from(roomRepository.save(room));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Room room = getDetailedOrThrow(id);
        if (bookingRepository.existsByRoomId(id)) {
            throw new BusinessRuleException("RN-12", "No se puede eliminar una sala que tiene reservas");
        }
        roomRepository.delete(room);
    }

    private void apply(Room room, RoomRequest request, Location location, String name) {
        room.setName(name);
        room.setType(request.type());
        room.setCapacity(request.capacity());
        room.setHourlyRate(request.hourlyRate());
        room.setActive(request.active() == null || request.active());
        room.setLocation(location);
        Set<Equipment> equipment = new HashSet<>();
        if (request.equipmentIds() != null) {
            for (Long equipmentId : request.equipmentIds()) {
                equipment.add(equipmentRepository.findById(equipmentId).orElseThrow(
                        () -> new ResourceNotFoundException("El equipamiento " + equipmentId + " no existe")));
            }
        }
        room.setEquipment(equipment);
    }

    private Location getLocation(Long id) {
        return locationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("La sede no existe"));
    }

    private Room getDetailedOrThrow(Long id) {
        return roomRepository.findDetailedById(id)
                .orElseThrow(() -> new ResourceNotFoundException("La sala no existe"));
    }
}
