package com.group6.pagetrail.service;

import com.group6.pagetrail.api.dto.*;
import com.group6.pagetrail.data.entity.LoanStatus;
import com.group6.pagetrail.data.entity.Member;
import com.group6.pagetrail.data.repository.*;
import com.group6.pagetrail.messaging.EventPublisher;
import com.group6.pagetrail.messaging.LibraryEvent;
import com.group6.pagetrail.messaging.RoutingKeys;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;

@Service
public class MemberService {

    private static final EnumSet<LoanStatus> OPEN = EnumSet.of(LoanStatus.ACTIVE, LoanStatus.OVERDUE);

    private final MemberRepository members;
    private final LoanRepository loans;
    private final NotificationRepository notifications;
    private final EventPublisher publisher;

    public MemberService(MemberRepository members, LoanRepository loans, NotificationRepository notifications,
                         EventPublisher publisher) {
        this.members = members;
        this.loans = loans;
        this.notifications = notifications;
        this.publisher = publisher;
    }

    @Transactional(readOnly = true)
    public List<MemberDto> list() {
        return members.findAllByOrderByFullNameAsc().stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public MemberDto get(Long id) { return toDto(find(id)); }

    @Transactional
    public MemberDto create(MemberRequest req) {
        String email = req.email().trim().toLowerCase();
        if (members.existsByEmailIgnoreCase(email)) {
            throw LibraryException.conflict("DUPLICATE_EMAIL", "A member with email " + email + " already exists");
        }
        Member m = members.save(new Member(req.fullName().trim(), email));
        publisher.publish(LibraryEvent.of(RoutingKeys.MEMBER_JOINED).member(m.getId())
                .summary(m.getFullName() + " joined the library (trust " + m.getTrustScore() + ", " + m.getTier() + ")")
                .build());
        return toDto(m);
    }

    @Transactional(readOnly = true)
    public List<LoanDto> loans(Long id) {
        find(id);
        return loans.findByMemberIdOrderByLoanedAtDesc(id).stream().map(LoanDto::from).toList();
    }

    @Transactional(readOnly = true)
    public List<NotificationDto> notifications(Long id) {
        find(id);
        return notifications.findTop30ByMemberIdOrderByCreatedAtDesc(id).stream().map(NotificationDto::from).toList();
    }

    @Transactional
    public void markNotificationsRead(Long id) {
        find(id);
        notifications.findTop30ByMemberIdOrderByCreatedAtDesc(id).forEach(n -> n.setReadFlag(true));
    }

    Member find(Long id) {
        return members.findById(id).orElseThrow(() -> LibraryException.notFound("Member", id));
    }

    private MemberDto toDto(Member m) {
        return MemberDto.from(m, loans.countByMemberIdAndStatusIn(m.getId(), OPEN),
                notifications.countByMemberIdAndReadFlagFalse(m.getId()));
    }
}
