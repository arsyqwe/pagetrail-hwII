package com.group6.pagetrail.data.repository;

import com.group6.pagetrail.data.entity.ProcessedMessage;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProcessedMessageRepository extends JpaRepository<ProcessedMessage, Long> {

    boolean existsByConsumerAndEventId(String consumer, String eventId);
}
