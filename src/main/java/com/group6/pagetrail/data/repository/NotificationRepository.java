package com.group6.pagetrail.data.repository;

import com.group6.pagetrail.data.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findTop30ByMemberIdOrderByCreatedAtDesc(Long memberId);

    long countByMemberIdAndReadFlagFalse(Long memberId);

    /** True if this RabbitMQ message already created a notification (duplicate delivery). */
    boolean existsBySourceEventId(String eventId);
}
