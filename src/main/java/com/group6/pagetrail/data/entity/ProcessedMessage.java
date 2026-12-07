package com.group6.pagetrail.data.entity;

import jakarta.persistence.*;

import java.time.Instant;

/**
 * Makes consumers idempotent: before handling a message, a consumer checks whether this (consumer, eventId)
 * pair already exists. RabbitMQ may deliver a message more than once (e.g. after a retry), and the unique
 * constraint guarantees that it is processed only once per consumer.
 */
@Entity
@Table(name = "processed_messages",
        uniqueConstraints = @UniqueConstraint(name = "uk_processed_consumer_event", columnNames = {"consumer", "event_id"}))
public class ProcessedMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Name of the consumer, e.g. "trust-score". */
    @Column(nullable = false, length = 60)
    private String consumer;

    @Column(name = "event_id", nullable = false, length = 64)
    private String eventId;

    @Column(name = "processed_at", nullable = false)
    private Instant processedAt;

    /** Required by Hibernate. */
    protected ProcessedMessage() { }

    public ProcessedMessage(String consumer, String eventId) {
        this.consumer = consumer;
        this.eventId = eventId;
        this.processedAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getConsumer() { return consumer; }
    public String getEventId() { return eventId; }
    public Instant getProcessedAt() { return processedAt; }
}
