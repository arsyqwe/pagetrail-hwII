package com.group6.pagetrail.messaging.listener;

import com.group6.pagetrail.api.dto.EventDto;
import com.group6.pagetrail.data.entity.EventRecord;
import com.group6.pagetrail.data.repository.EventRecordRepository;
import com.group6.pagetrail.messaging.LibraryEvent;
import com.group6.pagetrail.messaging.RabbitConfig;
import com.group6.pagetrail.messaging.SseHub;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Bound with "#": receives every event, stores it, and streams it live to the UI. */
@Component
public class AuditListener {

    private final EventRecordRepository repository;
    private final SseHub sseHub;

    public AuditListener(EventRecordRepository repository, SseHub sseHub) {
        this.repository = repository;
        this.sseHub = sseHub;
    }

    @Transactional
    @RabbitListener(queues = RabbitConfig.Q_AUDIT)
    public void onEvent(LibraryEvent event) {
        if (repository.existsByEventId(event.eventId())) return; // idempotent
        EventRecord saved = repository.save(new EventRecord(event.eventId(), event.routingKey(), event.bookId(),
                event.copyId(), event.memberId(), event.loanId(), event.reservationId(), event.summary(),
                event.occurredAt()));
        sseHub.broadcast("library-event", EventDto.from(saved));
    }
}
