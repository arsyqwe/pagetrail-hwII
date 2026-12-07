package com.group6.pagetrail.messaging;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The single message envelope that travels on the "library.events" exchange (serialized as JSON).
 * eventId makes consumers idempotent: a redelivered message is detected and ignored.
 */
public record LibraryEvent(
        String eventId,
        String routingKey,
        Instant occurredAt,
        Long bookId,
        Long copyId,
        Long memberId,
        Long loanId,
        Long reservationId,
        String summary,
        Map<String, Object> data) {

    public static Builder of(String routingKey) { return new Builder(routingKey); }

    public Object get(String key) { return data == null ? null : data.get(key); }

    public static final class Builder {
        private final String routingKey;
        private Long bookId, copyId, memberId, loanId, reservationId;
        private String summary;
        private final Map<String, Object> data = new LinkedHashMap<>();

        private Builder(String routingKey) { this.routingKey = routingKey; }

        public Builder book(Long id) { this.bookId = id; return this; }
        public Builder copy(Long id) { this.copyId = id; return this; }
        public Builder member(Long id) { this.memberId = id; return this; }
        public Builder loan(Long id) { this.loanId = id; return this; }
        public Builder reservation(Long id) { this.reservationId = id; return this; }
        public Builder summary(String s) { this.summary = s; return this; }
        public Builder put(String k, Object v) { this.data.put(k, v); return this; }

        public LibraryEvent build() {
            return new LibraryEvent(UUID.randomUUID().toString(), routingKey, Instant.now(),
                    bookId, copyId, memberId, loanId, reservationId, summary, Map.copyOf(data));
        }
    }
}
