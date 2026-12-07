package com.group6.pagetrail.messaging.listener;

import com.group6.pagetrail.messaging.LibraryEvent;
import com.group6.pagetrail.messaging.RabbitConfig;
import com.group6.pagetrail.messaging.RoutingKeys;
import com.group6.pagetrail.service.TrustService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class TrustScoreListener {

    private final TrustService trustService;

    public TrustScoreListener(TrustService trustService) {
        this.trustService = trustService;
    }

    @RabbitListener(queues = RabbitConfig.Q_TRUST)
    public void onEvent(LibraryEvent event) {
        switch (event.routingKey()) {
            case RoutingKeys.LOAN_RETURNED -> trustService.onReturned(event);
            case RoutingKeys.LOAN_OVERDUE -> trustService.onOverdue(event);
            default -> { }
        }
    }
}
