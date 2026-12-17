package com.coworkhub.business.service.impl;

import com.coworkhub.business.exception.BusinessRuleException;
import com.coworkhub.business.exception.ResourceNotFoundException;
import com.coworkhub.business.service.BookingService;
import com.coworkhub.business.service.ConsumptionService;
import com.coworkhub.persistence.entity.AdditionalService;
import com.coworkhub.persistence.entity.Booking;
import com.coworkhub.persistence.entity.BookingItem;
import com.coworkhub.persistence.entity.BookingStatus;
import com.coworkhub.persistence.entity.Member;
import com.coworkhub.persistence.entity.MemberStatus;
import com.coworkhub.persistence.entity.MembershipPlan;
import com.coworkhub.persistence.entity.Room;
import com.coworkhub.persistence.repository.AdditionalServiceRepository;
import com.coworkhub.persistence.repository.BookingRepository;
import com.coworkhub.persistence.repository.MemberRepository;
import com.coworkhub.persistence.repository.RoomRepository;
import com.coworkhub.presentation.dto.BookingRequest;
import com.coworkhub.presentation.dto.BookingResponse;
import com.coworkhub.presentation.dto.BookingServiceRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Booking use cases and business rules RN-01 to RN-10. */
@Service
public class BookingServiceImpl implements BookingService {

    private static final List<BookingStatus> ACTIVE = List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED);
    private static final long MIN_MINUTES = 30;
    private static final long MAX_MINUTES = 8 * 60;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal HALF = new BigDecimal("0.50");

    private final BookingRepository bookingRepository;
    private final RoomRepository roomRepository;
    private final MemberRepository memberRepository;
    private final AdditionalServiceRepository serviceRepository;
    private final ConsumptionService consumptionService;
    private final Clock clock;

    public BookingServiceImpl(BookingRepository bookingRepository, RoomRepository roomRepository,
                              MemberRepository memberRepository, AdditionalServiceRepository serviceRepository,
                              ConsumptionService consumptionService, Clock clock) {
        this.bookingRepository = bookingRepository;
        this.roomRepository = roomRepository;
        this.memberRepository = memberRepository;
        this.serviceRepository = serviceRepository;
        this.consumptionService = consumptionService;
        this.clock = clock;
    }

    /**
     * The room row is locked FIRST (before any other query) and the transaction reads committed data, so two
     * simultaneous requests for the same room run one after the other: the second one sees the booking of
     * the first and fails with RN-01. Checking availability and then saving would not be enough.
     */
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BookingResponse create(BookingRequest request, Long memberId) {
        Room room = roomRepository.findByIdForUpdate(request.roomId())
                .orElseThrow(() -> new ResourceNotFoundException("La sala no existe"));
        Member member = memberRepository.findDetailedById(memberId)
                .orElseThrow(() -> new ResourceNotFoundException("El miembro no existe"));
        LocalDateTime start = request.startTime();
        LocalDateTime end = request.endTime();
        LocalDateTime now = LocalDateTime.now(clock);

        if (member.getStatus() != MemberStatus.ACTIVE) {
            throw new BusinessRuleException("RN-05", "Un miembro suspendido no puede reservar");
        }
        if (!room.isActive()) {
            throw new BusinessRuleException("RN-04", "La sala no está activa");
        }
        if (request.attendees() > room.getCapacity()) {
            throw new BusinessRuleException("RN-04", "Los asistentes superan la capacidad de la sala");
        }
        validateDuration(start, end);
        validateSchedule(room, start, end, now);

        MembershipPlan plan = member.getPlan();
        if (bookingRepository.countActiveFuture(memberId, now, ACTIVE) >= plan.getMaxActiveBookings()) {
            throw new BusinessRuleException("RN-06",
                    "El miembro alcanzó el máximo de reservas activas de su plan");
        }
        if (bookingRepository.countOverlapping(room.getId(), start, end, ACTIVE) > 0) {
            throw new BusinessRuleException("RN-01", "La sala ya está reservada en ese horario");
        }

        Booking booking = new Booking();
        booking.setRoom(room);
        booking.setMember(member);
        booking.setStartTime(start);
        booking.setEndTime(end);
        booking.setAttendees(request.attendees());
        booking.setStatus(BookingStatus.PENDING);
        booking.setRoomCost(calculateRoomCost(member, room, start, end));
        addRequestedServices(booking, request.services());
        recalculateServicesCost(booking);
        booking.setCancellationFee(BigDecimal.ZERO.setScale(2));
        return BookingResponse.from(bookingRepository.save(booking));
    }

    @Override
    @Transactional(readOnly = true)
    public BookingResponse findById(Long id) {
        return BookingResponse.from(getOrThrow(id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookingResponse> search(Long memberId, Long roomId, LocalDate date, BookingStatus status) {
        LocalDateTime from = date == null ? null : date.atStartOfDay();
        LocalDateTime to = date == null ? null : date.plusDays(1).atStartOfDay();
        return bookingRepository.search(memberId, roomId, status, from, to).stream()
                .map(BookingResponse::from).toList();
    }

    @Override
    @Transactional
    public BookingResponse addService(Long bookingId, BookingServiceRequest request) {
        Booking booking = getOrThrow(bookingId);
        requirePendingForServices(booking);
        AdditionalService service = getService(request.serviceId());
        BookingItem existing = findItem(booking, service.getId());
        if (existing != null) {
            existing.setQuantity(existing.getQuantity() + request.quantity());
        } else {
            booking.addItem(newItem(service, request.quantity()));
        }
        recalculateServicesCost(booking);
        return BookingResponse.from(bookingRepository.save(booking));
    }

    @Override
    @Transactional
    public void removeService(Long bookingId, Long serviceId) {
        Booking booking = getOrThrow(bookingId);
        requirePendingForServices(booking);
        BookingItem item = findItem(booking, serviceId);
        if (item == null) {
            throw new ResourceNotFoundException("La reserva no tiene ese servicio");
        }
        booking.removeItem(item); // orphanRemoval deletes the row
        recalculateServicesCost(booking);
        bookingRepository.save(booking);
    }

    @Override
    @Transactional
    public BookingResponse confirm(Long id) {
        Booking booking = getOrThrow(id);
        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new BusinessRuleException("RN-09", "Solo una reserva PENDING puede confirmarse");
        }
        booking.setStatus(BookingStatus.CONFIRMED);
        return BookingResponse.from(bookingRepository.save(booking));
    }

    @Override
    @Transactional
    public BookingResponse complete(Long id) {
        Booking booking = getOrThrow(id);
        if (booking.getStatus() != BookingStatus.CONFIRMED) {
            throw new BusinessRuleException("RN-09", "Solo una reserva CONFIRMED puede completarse");
        }
        booking.setStatus(BookingStatus.COMPLETED);
        return BookingResponse.from(bookingRepository.save(booking));
    }

    /**
     * RN-08: 24 h or more ahead: no charge. Between 24 h and 2 h: 50 % of the room cost. Less than 2 h, or
     * already started: it cannot be cancelled.
     */
    @Override
    @Transactional
    public BookingResponse cancel(Long id) {
        Booking booking = getOrThrow(id);
        if (!ACTIVE.contains(booking.getStatus())) {
            throw new BusinessRuleException("RN-09", "Solo una reserva PENDING o CONFIRMED puede cancelarse");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        Duration notice = Duration.between(now, booking.getStartTime());
        if (notice.compareTo(Duration.ofHours(2)) < 0) {
            throw new BusinessRuleException("RN-08",
                    "No se puede cancelar con menos de 2 horas de anticipación o si ya empezó");
        }
        BigDecimal fee = notice.compareTo(Duration.ofHours(24)) >= 0
                ? BigDecimal.ZERO
                : booking.getRoomCost().multiply(HALF);
        fee = fee.setScale(2, RoundingMode.HALF_UP);
        booking.setCancellationFee(fee);
        booking.setTotalCost(fee);
        booking.setStatus(BookingStatus.CANCELLED);
        return BookingResponse.from(bookingRepository.save(booking));
    }

    // ---------------------------------------------------------------- rules

    /** RN-02: 30 min to 8 h, multiples of 30 min, starting and ending the same day. */
    private void validateDuration(LocalDateTime start, LocalDateTime end) {
        if (!end.isAfter(start) || !start.toLocalDate().equals(end.toLocalDate())) {
            throw new BusinessRuleException("RN-02", "La reserva debe empezar y terminar el mismo día");
        }
        long seconds = Duration.between(start, end).toSeconds();
        long minutes = seconds / 60;
        if (minutes < MIN_MINUTES || minutes > MAX_MINUTES || seconds % (30 * 60) != 0) {
            throw new BusinessRuleException("RN-02",
                    "La reserva dura entre 30 min y 8 h, en múltiplos de 30 min");
        }
    }

    /** RN-03: inside the opening hours of the location, in the future and with at least 1 h of notice. */
    private void validateSchedule(Room room, LocalDateTime start, LocalDateTime end, LocalDateTime now) {
        LocalTime opening = room.getLocation().getOpeningTime();
        LocalTime closing = room.getLocation().getClosingTime();
        if (start.toLocalTime().isBefore(opening) || end.toLocalTime().isAfter(closing)) {
            throw new BusinessRuleException("RN-03", "La reserva debe caer dentro del horario de la sede");
        }
        if (!start.isAfter(now)) {
            throw new BusinessRuleException("RN-03", "La reserva debe ser futura");
        }
        if (start.isBefore(now.plusHours(1))) {
            throw new BusinessRuleException("RN-03", "La reserva debe hacerse con al menos 1 hora de anticipación");
        }
    }

    /**
     * RN-07: the hours included in the plan (minus the hours already used in the month) are free; the extra
     * hours cost hourlyRate x (1 - overageDiscount / 100).
     */
    private BigDecimal calculateRoomCost(Member member, Room room, LocalDateTime start, LocalDateTime end) {
        BigDecimal hours = BigDecimal.valueOf(Duration.between(start, end).toMinutes())
                .divide(BigDecimal.valueOf(60), 4, RoundingMode.HALF_UP);
        BigDecimal used = consumptionService.usedHours(member.getId(), YearMonth.from(start));
        BigDecimal included = BigDecimal.valueOf(member.getPlan().getIncludedHoursPerMonth());
        BigDecimal remaining = included.subtract(used).max(BigDecimal.ZERO);
        BigDecimal overageHours = hours.subtract(remaining).max(BigDecimal.ZERO);
        BigDecimal discountFactor = BigDecimal.ONE.subtract(
                member.getPlan().getOverageDiscount().divide(HUNDRED, 4, RoundingMode.HALF_UP));
        return overageHours.multiply(room.getHourlyRate()).multiply(discountFactor)
                .setScale(2, RoundingMode.HALF_UP);
    }

    // -------------------------------------------------------------- helpers

    private void addRequestedServices(Booking booking, List<BookingServiceRequest> requested) {
        if (requested == null) {
            return;
        }
        Map<Long, Integer> quantities = new LinkedHashMap<>();
        for (BookingServiceRequest item : requested) {
            quantities.merge(item.serviceId(), item.quantity(), Integer::sum);
        }
        quantities.forEach((serviceId, quantity) -> booking.addItem(newItem(getService(serviceId), quantity)));
    }

    private BookingItem newItem(AdditionalService service, int quantity) {
        BookingItem item = new BookingItem();
        item.setAdditionalService(service);
        item.setQuantity(quantity);
        item.setAppliedUnitPrice(service.getUnitPrice()); // price in force when it is added
        return item;
    }

    private void recalculateServicesCost(Booking booking) {
        BigDecimal servicesCost = booking.getItems().stream()
                .map(i -> i.getAppliedUnitPrice().multiply(BigDecimal.valueOf(i.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        booking.setServicesCost(servicesCost);
        booking.setTotalCost(booking.getRoomCost().add(servicesCost).setScale(2, RoundingMode.HALF_UP));
    }

    private BookingItem findItem(Booking booking, Long serviceId) {
        return booking.getItems().stream()
                .filter(i -> i.getAdditionalService().getId().equals(serviceId))
                .findFirst().orElse(null);
    }

    /** RN-10: services can only change while the booking is PENDING. */
    private void requirePendingForServices(Booking booking) {
        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new BusinessRuleException("RN-10", "Los servicios solo se cambian mientras la reserva está PENDING");
        }
    }

    private AdditionalService getService(Long serviceId) {
        return serviceRepository.findById(serviceId)
                .orElseThrow(() -> new ResourceNotFoundException("El servicio adicional " + serviceId + " no existe"));
    }

    private Booking getOrThrow(Long id) {
        return bookingRepository.findDetailedById(id)
                .orElseThrow(() -> new ResourceNotFoundException("La reserva no existe"));
    }
}
