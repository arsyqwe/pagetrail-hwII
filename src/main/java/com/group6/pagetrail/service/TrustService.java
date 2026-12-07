package com.group6.pagetrail.service;

import com.group6.pagetrail.data.entity.Member;
import com.group6.pagetrail.data.entity.ProcessedMessage;
import com.group6.pagetrail.data.entity.Tier;
import com.group6.pagetrail.data.repository.MemberRepository;
import com.group6.pagetrail.data.repository.ProcessedMessageRepository;
import com.group6.pagetrail.messaging.EventPublisher;
import com.group6.pagetrail.messaging.LibraryEvent;
import com.group6.pagetrail.messaging.RoutingKeys;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Trust score rules (0..100):
 *   returned on time        → +5
 *   returned N days late    → -(3 × N), at most -20
 *   loan became overdue     → -10
 * The tier (BRONZE / SILVER / GOLD) follows the score and decides the loan limit.
 */
@Service
public class TrustService {

    static final String CONSUMER = "trust-score";

    private final MemberRepository members;
    private final ProcessedMessageRepository processed;
    private final EventPublisher publisher;

    public TrustService(MemberRepository members, ProcessedMessageRepository processed, EventPublisher publisher) {
        this.members = members;
        this.processed = processed;
        this.publisher = publisher;
    }

    public static int deltaForReturn(long daysLate) {
        return daysLate <= 0 ? 5 : -(int) Math.min(20, 3 * daysLate);
    }

    @Transactional
    public void onReturned(LibraryEvent e) {
        long daysLate = e.get("daysLate") instanceof Number n ? n.longValue() : 0;
        apply(e, deltaForReturn(daysLate), daysLate == 0 ? "on-time return" : daysLate + " day(s) late");
    }

    @Transactional
    public void onOverdue(LibraryEvent e) {
        apply(e, -10, "overdue loan");
    }

    private void apply(LibraryEvent e, int delta, String reason) {
        if (e.memberId() == null || processed.existsByConsumerAndEventId(CONSUMER, e.eventId())) return;
        Member m = members.findById(e.memberId()).orElse(null);
        if (m == null) return;
        Tier before = m.getTier();
        int oldScore = m.getTrustScore();
        m.setTrustScore(oldScore + delta);
        processed.save(new ProcessedMessage(CONSUMER, e.eventId()));
        Tier after = m.getTier();
        if (before != after) {
            publisher.publish(LibraryEvent.of(RoutingKeys.MEMBER_TIER_CHANGED).member(m.getId())
                    .summary(m.getFullName() + " moved " + before + " → " + after + " (trust " + oldScore + " → "
                            + m.getTrustScore() + ", " + reason + ")")
                    .put("from", before.name()).put("to", after.name()).put("score", m.getTrustScore())
                    .put("loanLimit", after.loanLimit()).build());
        }
    }
}
