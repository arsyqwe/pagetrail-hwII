package com.group6.pagetrail.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.time.Instant;

/**
 * Producer side of the messaging layer.
 *
 * Messages are sent only AFTER the database transaction commits. Otherwise a consumer could receive
 * "loan.created" for a loan row that was later rolled back (or not yet visible).
 */
@Component
public class EventPublisher {

    private static final Logger log = LoggerFactory.getLogger(EventPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    public EventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publish(LibraryEvent event) {
        afterCommit(() -> {
            rabbitTemplate.convertAndSend(RabbitConfig.EVENTS_EXCHANGE, event.routingKey(), event);
            log.info("▶ published {} [{}]", event.routingKey(), event.eventId());
        });
    }

    /** Schedules a timer by parking a message with a TTL in the delay queue of its kind. */
    public void scheduleTimer(TimerMessage.Kind kind, Long targetId, Instant fireAt) {
        long ttl = Math.max(0, Duration.between(Instant.now(), fireAt).toMillis());
        TimerMessage timer = new TimerMessage(kind, targetId, fireAt);
        afterCommit(() -> {
            rabbitTemplate.convertAndSend("", RabbitConfig.delayQueueFor(kind), timer, message -> {
                message.getMessageProperties().setExpiration(String.valueOf(ttl));
                return message;
            });
            log.info("⏱ timer {} for #{} fires in {} ms", kind, targetId, ttl);
        });
    }

    private void afterCommit(Runnable action) {
        Runnable safe = () -> {
            try {
                action.run();
            } catch (Exception ex) {
                // The DB change is already committed; we log instead of failing the HTTP request.
                log.error("Could not publish to RabbitMQ: {}", ex.getMessage());
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { safe.run(); }
            });
        } else {
            safe.run();
        }
    }
}
