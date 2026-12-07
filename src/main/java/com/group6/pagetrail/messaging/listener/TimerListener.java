package com.group6.pagetrail.messaging.listener;

import com.group6.pagetrail.messaging.RabbitConfig;
import com.group6.pagetrail.messaging.TimerMessage;
import com.group6.pagetrail.service.LoanService;
import com.group6.pagetrail.service.WaitlistService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/** Receives expired timers from the q.delay.* queues (via the dead-letter mechanism). */
@Component
public class TimerListener {

    private final LoanService loanService;
    private final WaitlistService waitlistService;

    public TimerListener(LoanService loanService, WaitlistService waitlistService) {
        this.loanService = loanService;
        this.waitlistService = waitlistService;
    }

    @RabbitListener(queues = RabbitConfig.Q_TIMERS)
    public void onTimer(TimerMessage timer) {
        switch (timer.kind()) {
            case LOAN_DUE_SOON -> loanService.onDueSoonTimer(timer.targetId());
            case LOAN_DUE -> loanService.onDueTimer(timer.targetId());
            case HOLD_EXPIRY -> waitlistService.onHoldExpiryTimer(timer.targetId());
        }
    }
}
