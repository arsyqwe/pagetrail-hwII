package com.group6.pagetrail.data.entity;

import jakarta.persistence.*;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/** A place in the waitlist of a book. Waitlists are first come, first served (ordered by createdAt). */
@Entity
@Table(name = "reservations", indexes = @Index(name = "idx_reservation_book_status", columnList = "book_id, status, created_at"))
public class Reservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "book_id", nullable = false)
    private Book book;

    @ManyToOne(optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReservationStatus status = ReservationStatus.WAITING;

    /** The copy put aside for this member while the reservation is READY. */
    @ManyToOne
    @JoinColumn(name = "hold_copy_id")
    private BookCopy holdCopy;

    @Column(name = "hold_expires_at")
    private Instant holdExpiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** Required by Hibernate. */
    protected Reservation() { }

    public Reservation(Book book, Member member) {
        this.book = book;
        this.member = member;
        this.createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    public Long getId() { return id; }
    public Book getBook() { return book; }
    public Member getMember() { return member; }
    public ReservationStatus getStatus() { return status; }
    public BookCopy getHoldCopy() { return holdCopy; }
    public Instant getHoldExpiresAt() { return holdExpiresAt; }
    public Instant getCreatedAt() { return createdAt; }

    public void setStatus(ReservationStatus status) { this.status = status; }
    public void setHoldCopy(BookCopy holdCopy) { this.holdCopy = holdCopy; }
    public void setHoldExpiresAt(Instant holdExpiresAt) {
        this.holdExpiresAt = holdExpiresAt == null ? null : holdExpiresAt.truncatedTo(ChronoUnit.MICROS);
    }
}
