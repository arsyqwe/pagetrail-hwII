package com.group6.pagetrail.messaging.listener;

import com.group6.pagetrail.messaging.LibraryEvent;
import com.group6.pagetrail.messaging.RabbitConfig;
import com.group6.pagetrail.service.NotificationService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class NotificationListener {

    private final NotificationService notificationService;

    public NotificationListener(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @RabbitListener(queues = RabbitConfig.Q_NOTIFICATIONS)
    public void onEvent(LibraryEvent event) {
        notificationService.handle(event);
    }
}
