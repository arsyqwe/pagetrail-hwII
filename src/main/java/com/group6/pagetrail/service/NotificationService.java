package com.group6.pagetrail.service;

import com.group6.pagetrail.api.dto.NotificationDto;
import com.group6.pagetrail.data.entity.Member;
import com.group6.pagetrail.data.entity.Notification;
import com.group6.pagetrail.data.repository.MemberRepository;
import com.group6.pagetrail.data.repository.NotificationRepository;
import com.group6.pagetrail.messaging.LibraryEvent;
import com.group6.pagetrail.messaging.RoutingKeys;
import com.group6.pagetrail.messaging.SseHub;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.group6.pagetrail.service.TimeFormat.fmt;

@Service
public class NotificationService {

    private final NotificationRepository notifications;
    private final MemberRepository members;
    private final SseHub sseHub;

    public NotificationService(NotificationRepository notifications, MemberRepository members, SseHub sseHub) {
        this.notifications = notifications;
        this.members = members;
        this.sseHub = sseHub;
    }

    @Transactional
    public void handle(LibraryEvent e) {
        if (e.memberId() == null) return;
        if (notifications.existsBySourceEventId(e.eventId())) return; // duplicate delivery
        Member member = members.findById(e.memberId())
                // Unrecoverable: retrying will not help → message goes to q.dead-letters
                .orElseThrow(() -> new AmqpRejectAndDontRequeueException(
                        "Cannot notify: member #" + e.memberId() + " does not exist (event " + e.eventId() + ")"));
        String text = text(e);
        if (text == null) return;
        Notification n = notifications.save(new Notification(member, e.routingKey(), text, e.eventId()));
        sseHub.broadcast("notification", NotificationDto.from(n));
    }

    static String text(LibraryEvent e) {
        Object title = e.get("title");
        return switch (e.routingKey()) {
            case RoutingKeys.LOAN_CREATED -> "You borrowed “%s” (copy %s). Please return it by %s."
                    .formatted(title, e.get("barcode"), fmt(e.get("dueAt")));
            case RoutingKeys.LOAN_RENEWED -> "“%s” was renewed. New due date: %s.".formatted(title, fmt(e.get("dueAt")));
            case RoutingKeys.LOAN_RETURNED -> {
                long late = e.get("daysLate") instanceof Number n ? n.longValue() : 0;
                yield late == 0 ? "Thanks for returning “%s” on time! +5 trust.".formatted(title)
                        : "“%s” was returned %d day(s) late. Fine: %s TL.".formatted(title, late, e.get("fine"));
            }
            case RoutingKeys.LOAN_DUE_SOON -> "Reminder: “%s” is due on %s.".formatted(title, fmt(e.get("dueAt")));
            case RoutingKeys.LOAN_OVERDUE -> "“%s” is overdue! Borrowing is blocked until you return it.".formatted(title);
            case RoutingKeys.RESERVATION_CREATED -> "You are #%s in the waitlist for “%s”.".formatted(e.get("position"), title);
            case RoutingKeys.RESERVATION_READY -> "Good news! “%s” (copy %s) is held for you until %s."
                    .formatted(title, e.get("barcode"), fmt(e.get("holdExpiresAt")));
            case RoutingKeys.RESERVATION_FULFILLED -> "You picked up your reserved copy of “%s”.".formatted(title);
            case RoutingKeys.RESERVATION_CANCELLED -> "Your reservation for “%s” was cancelled.".formatted(title);
            case RoutingKeys.RESERVATION_EXPIRED -> "Your hold on “%s” expired because it was not picked up.".formatted(title);
            case RoutingKeys.MEMBER_TIER_CHANGED -> "Your tier changed %s → %s. You can now hold %s book(s)."
                    .formatted(e.get("from"), e.get("to"), e.get("loanLimit"));
            default -> null;
        };
    }
}
