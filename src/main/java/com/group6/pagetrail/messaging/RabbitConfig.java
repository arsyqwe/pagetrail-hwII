package com.group6.pagetrail.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ topology (declared automatically by RabbitAdmin on first connection):
 *
 *   library.events (topic) ──► q.notifications  [loan.*, reservation.*, member.tier-changed]
 *                          ├─► q.trust-score    [loan.returned, loan.overdue]
 *                          ├─► q.waitlist       [loan.returned, reservation.expired/cancelled, copy.added]
 *                          └─► q.audit          [#]  (everything → event log + live SSE feed)
 *
 *   q.delay.due-soon / q.delay.due / q.delay.hold (no consumer, per-message TTL)
 *                          ──dead-letter──► library.timers ──► q.timers
 *
 *   One delay queue per timer kind: RabbitMQ only expires a message when it reaches the HEAD of its queue,
 *   so a 14-day loan timer in a shared queue would block a 2-day hold timer queued behind it.
 *   Inside one queue every timer has (almost) the same TTL, so FIFO order equals expiry order.
 *
 *   every consumer queue ──(after 3 failed attempts)──► library.dlx ──► q.dead-letters
 */
@Configuration
public class RabbitConfig {

    public static final String EVENTS_EXCHANGE = "library.events";
    public static final String TIMERS_EXCHANGE = "library.timers";
    public static final String DLX = "library.dlx";

    public static final String Q_NOTIFICATIONS = "q.notifications";
    public static final String Q_TRUST = "q.trust-score";
    public static final String Q_WAITLIST = "q.waitlist";
    public static final String Q_AUDIT = "q.audit";
    public static final String Q_DELAY_DUE_SOON = "q.delay.due-soon";
    public static final String Q_DELAY_DUE = "q.delay.due";
    public static final String Q_DELAY_HOLD = "q.delay.hold";
    public static final String Q_TIMERS = "q.timers";
    public static final String Q_DEAD = "q.dead-letters";

    public static final String[] ALL_QUEUES = {Q_NOTIFICATIONS, Q_TRUST, Q_WAITLIST, Q_AUDIT,
            Q_DELAY_DUE_SOON, Q_DELAY_DUE, Q_DELAY_HOLD, Q_TIMERS, Q_DEAD};

    // ---------- exchanges ----------
    @Bean TopicExchange eventsExchange() { return ExchangeBuilder.topicExchange(EVENTS_EXCHANGE).durable(true).build(); }
    @Bean DirectExchange timersExchange() { return ExchangeBuilder.directExchange(TIMERS_EXCHANGE).durable(true).build(); }
    @Bean DirectExchange deadLetterExchange() { return ExchangeBuilder.directExchange(DLX).durable(true).build(); }

    // ---------- queues ----------
    private static Queue consumerQueue(String name) {
        return QueueBuilder.durable(name)
                .withArgument("x-dead-letter-exchange", DLX)
                .withArgument("x-dead-letter-routing-key", "dead")
                .build();
    }

    @Bean Queue notificationsQueue() { return consumerQueue(Q_NOTIFICATIONS); }
    @Bean Queue trustQueue() { return consumerQueue(Q_TRUST); }
    @Bean Queue waitlistQueue() { return consumerQueue(Q_WAITLIST); }
    @Bean Queue auditQueue() { return consumerQueue(Q_AUDIT); }
    @Bean Queue timersQueue() { return consumerQueue(Q_TIMERS); }
    @Bean Queue deadLetterQueue() { return QueueBuilder.durable(Q_DEAD).build(); }

    /** Parking queue: nobody consumes it, messages leave only when their TTL expires. */
    private static Queue delayQueue(String name) {
        return QueueBuilder.durable(name)
                .withArgument("x-dead-letter-exchange", TIMERS_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", "timer")
                .build();
    }

    @Bean Queue delayDueSoonQueue() { return delayQueue(Q_DELAY_DUE_SOON); }
    @Bean Queue delayDueQueue() { return delayQueue(Q_DELAY_DUE); }
    @Bean Queue delayHoldQueue() { return delayQueue(Q_DELAY_HOLD); }

    /** The delay queue a timer of this kind waits in. */
    public static String delayQueueFor(TimerMessage.Kind kind) {
        return switch (kind) {
            case LOAN_DUE_SOON -> Q_DELAY_DUE_SOON;
            case LOAN_DUE -> Q_DELAY_DUE;
            case HOLD_EXPIRY -> Q_DELAY_HOLD;
        };
    }

    // ---------- bindings ----------
    @Bean Declarables bindings(TopicExchange eventsExchange, DirectExchange timersExchange, DirectExchange deadLetterExchange,
                               Queue notificationsQueue, Queue trustQueue, Queue waitlistQueue, Queue auditQueue,
                               Queue timersQueue, Queue deadLetterQueue) {
        return new Declarables(
                BindingBuilder.bind(notificationsQueue).to(eventsExchange).with("loan.*"),
                BindingBuilder.bind(notificationsQueue).to(eventsExchange).with("reservation.*"),
                BindingBuilder.bind(notificationsQueue).to(eventsExchange).with(RoutingKeys.MEMBER_TIER_CHANGED),

                BindingBuilder.bind(trustQueue).to(eventsExchange).with(RoutingKeys.LOAN_RETURNED),
                BindingBuilder.bind(trustQueue).to(eventsExchange).with(RoutingKeys.LOAN_OVERDUE),

                BindingBuilder.bind(waitlistQueue).to(eventsExchange).with(RoutingKeys.LOAN_RETURNED),
                BindingBuilder.bind(waitlistQueue).to(eventsExchange).with(RoutingKeys.RESERVATION_EXPIRED),
                BindingBuilder.bind(waitlistQueue).to(eventsExchange).with(RoutingKeys.COPY_ADDED),
                BindingBuilder.bind(waitlistQueue).to(eventsExchange).with(RoutingKeys.RESERVATION_CANCELLED),

                BindingBuilder.bind(auditQueue).to(eventsExchange).with("#"),

                BindingBuilder.bind(timersQueue).to(timersExchange).with("timer"),
                BindingBuilder.bind(deadLetterQueue).to(deadLetterExchange).with("dead")
        );
    }

    /** JSON instead of Java serialization; picked up by RabbitTemplate and all @RabbitListener containers. */
    @Bean MessageConverter jsonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }
}
