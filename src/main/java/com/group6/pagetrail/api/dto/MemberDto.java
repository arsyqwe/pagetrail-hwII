package com.group6.pagetrail.api.dto;

import com.group6.pagetrail.data.entity.Member;

import java.time.Instant;

public record MemberDto(Long id, String fullName, String email, int trustScore, String tier, int loanLimit,
                        long openLoans, long unreadNotifications, boolean active, Instant joinedAt) {
    public static MemberDto from(Member m, long openLoans, long unread) {
        return new MemberDto(m.getId(), m.getFullName(), m.getEmail(), m.getTrustScore(), m.getTier().name(),
                m.getTier().loanLimit(), openLoans, unread, m.isActive(), m.getJoinedAt());
    }
}
