package com.group6.pagetrail.data.entity;

import jakarta.persistence.*;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/** A message for a member, created by the notification consumer (e.g. "your held copy is ready"). */
@Entity
@Table(name = "notifications", indexes = @Index(name = "idx_notification_member", columnList = "member_id, created_at"))
public class Notification {

    private static final int MAX_MESSAGE = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    /** Routing key of the event that caused it, e.g. "loan.created" or "member.tier-changed". */
    @Column(nullable = false, length = 40)
    private String type;

    @Column(nullable = false, length = MAX_MESSAGE)
    private String message;

    @Column(name = "read_flag", nullable = false)
    private boolean readFlag;

    /**
     * eventId of the RabbitMQ message that created this notification. Unique, so a message delivered twice
     * can never create two notifications.
     */
    @Column(name = "source_event_id", unique = true, length = 64)
    private String sourceEventId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** Required by Hibernate. */
    protected Notification() { }

    public Notification(Member member, String type, String message, String sourceEventId) {
        this.member = member;
        this.type = type;
        this.message = message.length() > MAX_MESSAGE ? message.substring(0, MAX_MESSAGE) : message;
        this.sourceEventId = sourceEventId;
        this.createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    public Long getId() { return id; }
    public Member getMember() { return member; }
    public String getType() { return type; }
    public String getMessage() { return message; }
    public boolean isReadFlag() { return readFlag; }
    public String getSourceEventId() { return sourceEventId; }
    public Instant getCreatedAt() { return createdAt; }

    public void setReadFlag(boolean readFlag) { this.readFlag = readFlag; }
}
