package com.group6.pagetrail.api.dto;

import com.group6.pagetrail.data.entity.Notification;

import java.time.Instant;

public record NotificationDto(Long id, Long memberId, String memberName, String type, String message,
                              boolean read, Instant createdAt) {
    public static NotificationDto from(Notification n) {
        return new NotificationDto(n.getId(), n.getMember().getId(), n.getMember().getFullName(), n.getType(),
                n.getMessage(), n.isReadFlag(), n.getCreatedAt());
    }
}
