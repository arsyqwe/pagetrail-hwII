package com.group6.pagetrail.messaging.listener;

import com.group6.pagetrail.messaging.LibraryEvent;
import com.group6.pagetrail.messaging.RabbitConfig;
import com.group6.pagetrail.service.WaitlistService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * A copy that comes back (returned, newly added, or released from an expired hold) is in SHELVING state.
 * This consumer decides where it goes: to the first person in the waitlist (ON_HOLD) or back to the shelf.
 */
@Component
public class WaitlistListener {

    private final WaitlistService waitlistService;

    public WaitlistListener(WaitlistService waitlistService) {
        this.waitlistService = waitlistService;
    }

    @RabbitListener(queues = RabbitConfig.Q_WAITLIST)
    public void onEvent(LibraryEvent event) {
        if (event.copyId() != null) {
            waitlistService.dispatchCopy(event.copyId());
        }
    }
}
