package com.group6.pagetrail.data.entity;

import jakarta.persistence.*;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Audit log: one row for every event consumed from RabbitMQ. The ids are plain columns (not foreign keys)
 * on purpose: the log must stay readable even if a referenced row is deleted later.
 */
@Entity
@Table(name = "event_records", indexes = {
        @Index(name = "idx_event_copy", columnList = "copy_id, occurred_at"),
        @Index(name = "idx_event_member", columnList = "member_id")
})
public class EventRecord {

    private static final int MAX_SUMMARY = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Unique id of the message. The unique constraint makes storing the same message twice impossible. */
    @Column(name = "event_id", nullable = false, unique = true, length = 64)
    private String eventId;

    @Column(name = "routing_key", nullable = false, length = 60)
    private String routingKey;

    @Column(name = "book_id")
    private Long bookId;

    @Column(name = "copy_id")
    private Long copyId;

    @Column(name = "member_id")
    private Long memberId;

    @Column(name = "loan_id")
    private Long loanId;

    @Column(name = "reservation_id")
    private Long reservationId;

    @Column(length = MAX_SUMMARY)
    private String summary;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(name = "consumed_at", nullable = false)
    private Instant consumedAt;

    /** Required by Hibernate. */
    protected EventRecord() { }

    public EventRecord(String eventId, String routingKey, Long bookId, Long copyId, Long memberId, Long loanId,
                       Long reservationId, String summary, Instant occurredAt) {
        this.eventId = eventId;
        this.routingKey = routingKey;
        this.bookId = bookId;
        this.copyId = copyId;
        this.memberId = memberId;
        this.loanId = loanId;
        this.reservationId = reservationId;
        this.summary = cut(summary, MAX_SUMMARY);
        this.occurredAt = (occurredAt == null ? Instant.now() : occurredAt).truncatedTo(ChronoUnit.MICROS);
        this.consumedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    private static String cut(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }

    public Long getId() { return id; }
    public String getEventId() { return eventId; }
    public String getRoutingKey() { return routingKey; }
    public Long getBookId() { return bookId; }
    public Long getCopyId() { return copyId; }
    public Long getMemberId() { return memberId; }
    public Long getLoanId() { return loanId; }
    public Long getReservationId() { return reservationId; }
    public String getSummary() { return summary; }
    public Instant getOccurredAt() { return occurredAt; }
    public Instant getConsumedAt() { return consumedAt; }
}
