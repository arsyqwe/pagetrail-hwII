package com.group6.pagetrail.api.dto;

import com.group6.pagetrail.data.entity.EventRecord;

import java.time.Instant;

public record EventDto(Long id, String eventId, String routingKey, Long bookId, Long copyId, Long memberId,
                       Long loanId, Long reservationId, String summary, Instant occurredAt, Instant consumedAt) {
    public static EventDto from(EventRecord e) {
        return new EventDto(e.getId(), e.getEventId(), e.getRoutingKey(), e.getBookId(), e.getCopyId(),
                e.getMemberId(), e.getLoanId(), e.getReservationId(), e.getSummary(), e.getOccurredAt(),
                e.getConsumedAt());
    }
}
