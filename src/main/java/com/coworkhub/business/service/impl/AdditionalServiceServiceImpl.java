package com.coworkhub.business.service.impl;

import com.coworkhub.business.exception.BusinessRuleException;
import com.coworkhub.business.exception.ResourceNotFoundException;
import com.coworkhub.business.service.AdditionalServiceService;
import com.coworkhub.persistence.entity.AdditionalService;
import com.coworkhub.persistence.repository.AdditionalServiceRepository;
import com.coworkhub.persistence.repository.BookingItemRepository;
import com.coworkhub.presentation.dto.ServiceRequest;
import com.coworkhub.presentation.dto.ServiceResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AdditionalServiceServiceImpl implements AdditionalServiceService {

    private final AdditionalServiceRepository serviceRepository;
    private final BookingItemRepository bookingItemRepository;

    public AdditionalServiceServiceImpl(AdditionalServiceRepository serviceRepository,
                                        BookingItemRepository bookingItemRepository) {
        this.serviceRepository = serviceRepository;
        this.bookingItemRepository = bookingItemRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceResponse> findAll() {
        return serviceRepository.findAll().stream().map(ServiceResponse::from).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ServiceResponse findById(Long id) {
        return ServiceResponse.from(getOrThrow(id));
    }

    @Override
    @Transactional
    public ServiceResponse create(ServiceRequest request) {
        String name = request.name().trim();
        if (serviceRepository.existsByName(name)) {
            throw new BusinessRuleException("RN-11", "Ya existe un servicio adicional con ese nombre");
        }
        AdditionalService service = new AdditionalService();
        service.setName(name);
        service.setUnitPrice(request.unitPrice());
        return ServiceResponse.from(serviceRepository.save(service));
    }

    @Override
    @Transactional
    public ServiceResponse update(Long id, ServiceRequest request) {
        AdditionalService service = getOrThrow(id);
        String name = request.name().trim();
        if (serviceRepository.existsByNameAndIdNot(name, id)) {
            throw new BusinessRuleException("RN-11", "Ya existe un servicio adicional con ese nombre");
        }
        service.setName(name);
        service.setUnitPrice(request.unitPrice());
        return ServiceResponse.from(serviceRepository.save(service));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        AdditionalService service = getOrThrow(id);
        if (bookingItemRepository.existsByAdditionalServiceId(id)) {
            throw new BusinessRuleException("RN-12", "No se puede eliminar un servicio usado en reservas");
        }
        serviceRepository.delete(service);
    }

    private AdditionalService getOrThrow(Long id) {
        return serviceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("El servicio adicional no existe"));
    }
}
