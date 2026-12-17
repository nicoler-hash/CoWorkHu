package com.coworkhub.business.service;

import com.coworkhub.presentation.dto.LocationRequest;
import com.coworkhub.presentation.dto.LocationResponse;

import java.util.List;

public interface LocationService {

    List<LocationResponse> findAll();

    LocationResponse findById(Long id);

    LocationResponse create(LocationRequest request);

    LocationResponse update(Long id, LocationRequest request);

    void delete(Long id);
}
