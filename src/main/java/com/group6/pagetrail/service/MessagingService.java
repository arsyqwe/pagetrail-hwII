package com.group6.pagetrail.service;

import com.group6.pagetrail.api.dto.QueueStatDto;
import com.group6.pagetrail.messaging.LibraryEvent;
import com.group6.pagetrail.messaging.RabbitConfig;
import com.group6.pagetrail.messaging.RoutingKeys;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.QueueInformation;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class MessagingService {

    private final AmqpAdmin admin;
    private final RabbitTemplate rabbitTemplate;

    public MessagingService(AmqpAdmin admin, RabbitTemplate rabbitTemplate) {
        this.admin = admin;
        this.rabbitTemplate = rabbitTemplate;
    }

    /** Live queue depth and consumer count, read from the broker. */
    public List<QueueStatDto> queueStats() {
        List<QueueStatDto> out = new ArrayList<>();
        for (String q : RabbitConfig.ALL_QUEUES) {
            try {
                QueueInformation info = admin.getQueueInfo(q);
                out.add(info == null ? new QueueStatDto(q, 0, 0, false)
                        : new QueueStatDto(q, info.getMessageCount(), info.getConsumerCount(), true));
            } catch (Exception ex) {
                out.add(new QueueStatDto(q, 0, 0, false));
            }
        }
        return out;
    }

    /**
     * Error-handling demo: publishes an event that refers to a member that does not exist.
     * The notification consumer retries 3 times, then rejects it and RabbitMQ routes it to q.dead-letters.
     */
    public LibraryEvent sendPoisonMessage() {
        LibraryEvent poison = LibraryEvent.of(RoutingKeys.LOAN_CREATED).member(-1L)
                .summary("⚠ Poison message: refers to member #-1 that does not exist")
                .put("title", "Ghost Book").put("barcode", "PT-0000-00").build();
        rabbitTemplate.convertAndSend(RabbitConfig.EVENTS_EXCHANGE, poison.routingKey(), poison);
        return poison;
    }
}
