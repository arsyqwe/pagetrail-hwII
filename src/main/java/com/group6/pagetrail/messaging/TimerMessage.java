package com.group6.pagetrail.messaging;

import java.time.Instant;

/**
 * A "wake me up later" message. It is parked in a q.delay.* queue with a per-message TTL; when the TTL expires
 * RabbitMQ dead-letters it into q.timers, where TimerListener handles it. No delayed-message plugin needed.
 */
public record TimerMessage(Kind kind, Long targetId, Instant fireAt) {
    public enum Kind { LOAN_DUE_SOON, LOAN_DUE, HOLD_EXPIRY }
}
