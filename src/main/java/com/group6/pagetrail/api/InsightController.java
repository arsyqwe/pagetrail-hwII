package com.group6.pagetrail.api;

import com.group6.pagetrail.api.dto.*;
import com.group6.pagetrail.messaging.LibraryEvent;
import com.group6.pagetrail.messaging.SseHub;
import com.group6.pagetrail.service.InsightService;
import com.group6.pagetrail.service.MessagingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Insights & Messaging", description = "Dashboard, live event stream, queue monitor, book passport")
public class InsightController {

    private final InsightService insightService;
    private final MessagingService messagingService;
    private final SseHub sseHub;

    public InsightController(InsightService insightService, MessagingService messagingService, SseHub sseHub) {
        this.insightService = insightService;
        this.messagingService = messagingService;
        this.sseHub = sseHub;
    }

    @GetMapping("/stats")
    public StatsDto stats() { return insightService.stats(); }

    @GetMapping("/events")
    public List<EventDto> events() { return insightService.recentEvents(); }

    @GetMapping(path = "/events/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "Server-Sent Events: every message consumed from RabbitMQ is pushed here live")
    public SseEmitter stream() { return sseHub.register(); }

    @GetMapping("/copies/{id}/passport")
    @Operation(summary = "Book Passport – full life story of one physical copy")
    public PassportDto passport(@PathVariable Long id) { return insightService.passport(id); }

    @GetMapping("/messaging/queues")
    @Operation(summary = "Live RabbitMQ queue depths and consumer counts")
    public List<QueueStatDto> queues() { return messagingService.queueStats(); }

    @PostMapping("/messaging/poison")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Error-handling demo: send a message that fails and ends up in q.dead-letters")
    public LibraryEvent poison() { return messagingService.sendPoisonMessage(); }
}
