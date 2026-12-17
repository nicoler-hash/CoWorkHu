package com.coworkhub.security;

import com.coworkhub.persistence.repository.BookingRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

/** Resource-owner checks used from @PreAuthorize expressions: @ownership.isOwnMember(authentication, #id). */
@Component("ownership")
public class Ownership {

    private final BookingRepository bookingRepository;

    public Ownership(BookingRepository bookingRepository) {
        this.bookingRepository = bookingRepository;
    }

    public boolean isOwnMember(Authentication authentication, Long memberId) {
        return CurrentUser.memberId(authentication).map(id -> id.equals(memberId)).orElse(false);
    }

    /** A booking that does not exist is let through so the service answers 404 instead of 403. */
    public boolean isOwnBooking(Authentication authentication, Long bookingId) {
        return bookingRepository.findMemberIdById(bookingId)
                .map(ownerId -> isOwnMember(authentication, ownerId))
                .orElse(true);
    }
}
