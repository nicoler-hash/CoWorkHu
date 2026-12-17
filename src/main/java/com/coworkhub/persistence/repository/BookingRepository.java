package com.coworkhub.persistence.repository;

import com.coworkhub.persistence.entity.Booking;
import com.coworkhub.persistence.entity.BookingStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    /** RN-01: two bookings overlap when each one starts before the other ends (touching is allowed). */
    @Query("select count(b) from Booking b where b.room.id = :roomId and b.status in :statuses "
            + "and b.startTime < :end and b.endTime > :start")
    long countOverlapping(@Param("roomId") Long roomId, @Param("start") LocalDateTime start,
                          @Param("end") LocalDateTime end, @Param("statuses") Collection<BookingStatus> statuses);

    @Query("select distinct b.room.id from Booking b where b.room.location.id = :locationId "
            + "and b.status in :statuses and b.startTime < :end and b.endTime > :start")
    List<Long> findBookedRoomIds(@Param("locationId") Long locationId, @Param("start") LocalDateTime start,
                                 @Param("end") LocalDateTime end,
                                 @Param("statuses") Collection<BookingStatus> statuses);

    /** RN-06: active (PENDING or CONFIRMED) bookings of a member that have not started yet. */
    @Query("select count(b) from Booking b where b.member.id = :memberId and b.status in :statuses "
            + "and b.startTime > :now")
    long countActiveFuture(@Param("memberId") Long memberId, @Param("now") LocalDateTime now,
                           @Param("statuses") Collection<BookingStatus> statuses);

    /** Bookings that consume hours in a period: not cancelled, or cancelled with a fee (hours not returned). */
    @Query("select b from Booking b where b.member.id = :memberId and b.startTime >= :periodStart and b.startTime < :periodEnd "
            + "and (b.status in :counted or (b.status = :cancelled and b.cancellationFee > 0))")
    List<Booking> findConsuming(@Param("memberId") Long memberId, @Param("periodStart") LocalDateTime periodStart,
                                @Param("periodEnd") LocalDateTime periodEnd, @Param("counted") Collection<BookingStatus> counted,
                                @Param("cancelled") BookingStatus cancelled);

    @EntityGraph(attributePaths = {"room", "member", "items", "items.additionalService"})
    @Query("select b from Booking b where b.id = :id")
    Optional<Booking> findDetailedById(@Param("id") Long id);

    @EntityGraph(attributePaths = {"room", "member", "items", "items.additionalService"})
    @Query("select b from Booking b where (:memberId is null or b.member.id = :memberId) "
            + "and (:roomId is null or b.room.id = :roomId) "
            + "and (:status is null or b.status = :status) "
            + "and (:periodStart is null or b.startTime >= :periodStart) "
            + "and (:periodEnd is null or b.startTime < :periodEnd) "
            + "order by b.startTime")
    List<Booking> search(@Param("memberId") Long memberId, @Param("roomId") Long roomId,
                         @Param("status") BookingStatus status, @Param("periodStart") LocalDateTime periodStart,
                         @Param("periodEnd") LocalDateTime periodEnd);

    @Query("select b.member.id from Booking b where b.id = :id")
    Optional<Long> findMemberIdById(@Param("id") Long id);

    boolean existsByRoomId(Long roomId);

    boolean existsByMemberId(Long memberId);
}
