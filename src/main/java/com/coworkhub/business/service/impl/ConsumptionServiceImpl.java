package com.coworkhub.business.service.impl;

import com.coworkhub.business.exception.ResourceNotFoundException;
import com.coworkhub.business.service.ConsumptionService;
import com.coworkhub.persistence.entity.Booking;
import com.coworkhub.persistence.entity.BookingStatus;
import com.coworkhub.persistence.entity.Member;
import com.coworkhub.persistence.repository.BookingRepository;
import com.coworkhub.persistence.repository.MemberRepository;
import com.coworkhub.presentation.dto.ConsumptionResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

/**
 * Hours consumed by a member in a month. Counts PENDING, CONFIRMED and COMPLETED bookings by the month of
 * their start time, plus cancelled bookings that carry a fee (RN-08 only returns the hours when the
 * cancellation had no charge).
 */
@Service
public class ConsumptionServiceImpl implements ConsumptionService {

    private static final List<BookingStatus> COUNTED = List.of(
            BookingStatus.PENDING, BookingStatus.CONFIRMED, BookingStatus.COMPLETED);

    private final BookingRepository bookingRepository;
    private final MemberRepository memberRepository;

    public ConsumptionServiceImpl(BookingRepository bookingRepository, MemberRepository memberRepository) {
        this.bookingRepository = bookingRepository;
        this.memberRepository = memberRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public ConsumptionResponse getConsumption(Long memberId, YearMonth month) {
        Member member = memberRepository.findDetailedById(memberId)
                .orElseThrow(() -> new ResourceNotFoundException("El miembro no existe"));
        BigDecimal included = BigDecimal.valueOf(member.getPlan().getIncludedHoursPerMonth()).setScale(2);
        BigDecimal used = usedHours(memberId, month);
        BigDecimal remaining = included.subtract(used).max(BigDecimal.ZERO);
        BigDecimal overage = used.subtract(included).max(BigDecimal.ZERO);
        return new ConsumptionResponse(memberId, month.toString(), included, used, remaining, overage);
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal usedHours(Long memberId, YearMonth month) {
        LocalDateTime start = month.atDay(1).atStartOfDay();
        LocalDateTime end = month.plusMonths(1).atDay(1).atStartOfDay();
        List<Booking> bookings = bookingRepository.findConsuming(memberId, start, end, COUNTED,
                BookingStatus.CANCELLED);
        long minutes = bookings.stream()
                .mapToLong(b -> Duration.between(b.getStartTime(), b.getEndTime()).toMinutes())
                .sum();
        return BigDecimal.valueOf(minutes).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
    }
}
