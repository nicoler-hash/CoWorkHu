package com.coworkhub.business.service;

import com.coworkhub.persistence.entity.BookingStatus;
import com.coworkhub.presentation.dto.BookingRequest;
import com.coworkhub.presentation.dto.BookingResponse;
import com.coworkhub.presentation.dto.BookingServiceRequest;

import java.time.LocalDate;
import java.util.List;

public interface BookingService {

    BookingResponse create(BookingRequest request, Long memberId);

    BookingResponse findById(Long id);

    List<BookingResponse> search(Long memberId, Long roomId, LocalDate date, BookingStatus status);

    BookingResponse addService(Long bookingId, BookingServiceRequest request);

    void removeService(Long bookingId, Long serviceId);

    BookingResponse confirm(Long id);

    BookingResponse cancel(Long id);

    BookingResponse complete(Long id);
}
