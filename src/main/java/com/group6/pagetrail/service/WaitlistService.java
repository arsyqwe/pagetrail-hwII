package com.group6.pagetrail.service;

import com.group6.pagetrail.config.LibraryProperties;
import com.group6.pagetrail.data.entity.*;
import com.group6.pagetrail.data.repository.BookCopyRepository;
import com.group6.pagetrail.data.repository.ReservationRepository;
import com.group6.pagetrail.messaging.EventPublisher;
import com.group6.pagetrail.messaging.LibraryEvent;
import com.group6.pagetrail.messaging.RoutingKeys;
import com.group6.pagetrail.messaging.TimerMessage;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/** Consumer-side logic that moves SHELVING copies either to the waitlist or back to the shelf. */
@Service
public class WaitlistService {

    private final BookCopyRepository copies;
    private final ReservationRepository reservations;
    private final EventPublisher publisher;
    private final LibraryProperties props;

    public WaitlistService(BookCopyRepository copies, ReservationRepository reservations, EventPublisher publisher,
                           LibraryProperties props) {
        this.copies = copies;
        this.reservations = reservations;
        this.publisher = publisher;
        this.props = props;
    }

    @Transactional
    public void dispatchCopy(Long copyId) {
        BookCopy copy = copies.findById(copyId).orElse(null);
        if (copy == null || copy.getStatus() != CopyStatus.SHELVING) return; // already handled → idempotent
        Book book = copy.getBook();

        Optional<Reservation> next = reservations.findFirstByBookIdAndStatusOrderByCreatedAtAscIdAsc(
                book.getId(), ReservationStatus.WAITING);
        if (next.isPresent()) {
            Reservation r = next.get();
            Instant expires = Instant.now().plus(props.days(props.holdDays()));
            r.setStatus(ReservationStatus.READY);
            r.setHoldCopy(copy);
            r.setHoldExpiresAt(expires);
            copy.setStatus(CopyStatus.ON_HOLD);
            publisher.publish(LibraryEvent.of(RoutingKeys.RESERVATION_READY).book(book.getId()).copy(copyId)
                    .member(r.getMember().getId()).reservation(r.getId())
                    .summary("Copy " + copy.getBarcode() + " is held for " + r.getMember().getFullName())
                    .put("title", book.getTitle()).put("barcode", copy.getBarcode())
                    .put("holdExpiresAt", expires.toString()).build());
            publisher.scheduleTimer(TimerMessage.Kind.HOLD_EXPIRY, r.getId(), expires);
        } else {
            copy.setStatus(CopyStatus.AVAILABLE);
            publisher.publish(LibraryEvent.of(RoutingKeys.COPY_SHELVED).book(book.getId()).copy(copyId)
                    .summary("Copy " + copy.getBarcode() + " of “" + book.getTitle() + "” is back on the shelf")
                    .put("title", book.getTitle()).build());
        }
    }

    /** Hold not picked up in time → reservation expires and the copy moves on to the next person. */
    @Transactional
    public void onHoldExpiryTimer(Long reservationId) {
        Reservation r = reservations.findById(reservationId).orElse(null);
        if (r == null || r.getStatus() != ReservationStatus.READY) return;
        if (Instant.now().plus(Duration.ofMillis(500)).isBefore(r.getHoldExpiresAt())) {
            publisher.scheduleTimer(TimerMessage.Kind.HOLD_EXPIRY, reservationId, r.getHoldExpiresAt());
            return;
        }
        r.setStatus(ReservationStatus.EXPIRED);
        BookCopy copy = r.getHoldCopy();
        copy.setStatus(CopyStatus.SHELVING);
        publisher.publish(LibraryEvent.of(RoutingKeys.RESERVATION_EXPIRED).book(r.getBook().getId()).copy(copy.getId())
                .member(r.getMember().getId()).reservation(reservationId)
                .summary(r.getMember().getFullName() + " did not pick up “" + r.getBook().getTitle() + "”; hold expired")
                .put("title", r.getBook().getTitle()).build());
    }
}
