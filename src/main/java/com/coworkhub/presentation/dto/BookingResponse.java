package com.coworkhub.presentation.dto;

import com.coworkhub.persistence.entity.Booking;
import com.coworkhub.persistence.entity.BookingStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

public record BookingResponse(Long id, Long memberId, String memberName, Long roomId, String roomName,
                              LocalDateTime startTime, LocalDateTime endTime, Integer attendees,
                              BookingStatus status, BigDecimal roomCost, BigDecimal servicesCost,
                              BigDecimal totalCost, BigDecimal cancellationFee, List<BookingItemResponse> items) {

    public static BookingResponse from(Booking b) {
        List<BookingItemResponse> items = b.getItems().stream()
                .map(BookingItemResponse::from)
                .sorted(Comparator.comparing(BookingItemResponse::serviceId))
                .toList();
        return new BookingResponse(b.getId(), b.getMember().getId(), b.getMember().getFullName(),
                b.getRoom().getId(), b.getRoom().getName(), b.getStartTime(), b.getEndTime(), b.getAttendees(),
                b.getStatus(), b.getRoomCost(), b.getServicesCost(), b.getTotalCost(), b.getCancellationFee(),
                items);
    }
}
