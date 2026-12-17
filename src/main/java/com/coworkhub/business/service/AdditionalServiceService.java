package com.coworkhub.business.service;

import com.coworkhub.presentation.dto.ServiceRequest;
import com.coworkhub.presentation.dto.ServiceResponse;

import java.util.List;

public interface AdditionalServiceService {

    List<ServiceResponse> findAll();

    ServiceResponse findById(Long id);

    ServiceResponse create(ServiceRequest request);

    ServiceResponse update(Long id, ServiceRequest request);

    void delete(Long id);
}
