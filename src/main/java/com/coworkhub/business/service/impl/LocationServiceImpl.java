package com.coworkhub.business.service.impl;

import com.coworkhub.business.exception.BadRequestException;
import com.coworkhub.business.exception.BusinessRuleException;
import com.coworkhub.business.exception.ResourceNotFoundException;
import com.coworkhub.business.service.LocationService;
import com.coworkhub.persistence.entity.Location;
import com.coworkhub.persistence.repository.LocationRepository;
import com.coworkhub.persistence.repository.RoomRepository;
import com.coworkhub.presentation.dto.LocationRequest;
import com.coworkhub.presentation.dto.LocationResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class LocationServiceImpl implements LocationService {

    private final LocationRepository locationRepository;
    private final RoomRepository roomRepository;

    public LocationServiceImpl(LocationRepository locationRepository, RoomRepository roomRepository) {
        this.locationRepository = locationRepository;
        this.roomRepository = roomRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LocationResponse> findAll() {
        return locationRepository.findAll().stream().map(LocationResponse::from).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public LocationResponse findById(Long id) {
        return LocationResponse.from(getOrThrow(id));
    }

    @Override
    @Transactional
    public LocationResponse create(LocationRequest request) {
        Location location = new Location();
        apply(location, request);
        return LocationResponse.from(locationRepository.save(location));
    }

    @Override
    @Transactional
    public LocationResponse update(Long id, LocationRequest request) {
        Location location = getOrThrow(id);
        apply(location, request);
        return LocationResponse.from(locationRepository.save(location));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Location location = getOrThrow(id);
        if (roomRepository.existsByLocationId(id)) {
            throw new BusinessRuleException("RN-12", "No se puede eliminar una sede que tiene salas");
        }
        locationRepository.delete(location);
    }

    private void apply(Location location, LocationRequest request) {
        if (!request.closingTime().isAfter(request.openingTime())) {
            throw new BadRequestException("closingTime debe ser posterior a openingTime");
        }
        location.setName(request.name().trim());
        location.setCity(request.city().trim());
        location.setAddress(request.address().trim());
        location.setOpeningTime(request.openingTime());
        location.setClosingTime(request.closingTime());
    }

    private Location getOrThrow(Long id) {
        return locationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("La sede no existe"));
    }
}
