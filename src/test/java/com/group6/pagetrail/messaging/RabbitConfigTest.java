package com.group6.pagetrail.messaging;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Queue;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Messaging layer test: every timer kind has its own delay queue, and every delay queue
 * dead-letters expired messages to the timers exchange (so they reach q.timers).
 */
class RabbitConfigTest {

    private final RabbitConfig config = new RabbitConfig();

    @Test
    void eachTimerKindHasItsOwnDelayQueue() {
        assertThat(RabbitConfig.delayQueueFor(TimerMessage.Kind.LOAN_DUE_SOON)).isEqualTo(RabbitConfig.Q_DELAY_DUE_SOON);
        assertThat(RabbitConfig.delayQueueFor(TimerMessage.Kind.LOAN_DUE)).isEqualTo(RabbitConfig.Q_DELAY_DUE);
        assertThat(RabbitConfig.delayQueueFor(TimerMessage.Kind.HOLD_EXPIRY)).isEqualTo(RabbitConfig.Q_DELAY_HOLD);
    }

    @Test
    void delayQueuesDeadLetterToTheTimersExchange() {
        for (Queue q : new Queue[]{config.delayDueSoonQueue(), config.delayDueQueue(), config.delayHoldQueue()}) {
            assertThat(q.isDurable()).isTrue();
            assertThat(q.getArguments())
                    .containsEntry("x-dead-letter-exchange", RabbitConfig.TIMERS_EXCHANGE)
                    .containsEntry("x-dead-letter-routing-key", "timer");
        }
    }

    @Test
    void consumerQueuesSendFailedMessagesToTheDeadLetterExchange() {
        for (Queue q : new Queue[]{config.notificationsQueue(), config.trustQueue(), config.waitlistQueue(),
                config.auditQueue(), config.timersQueue()}) {
            assertThat(q.getArguments()).containsEntry("x-dead-letter-exchange", RabbitConfig.DLX);
        }
    }
}
