package com.group6.pagetrail.data.repository;

import com.group6.pagetrail.data.entity.EventRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EventRecordRepository extends JpaRepository<EventRecord, Long> {

    List<EventRecord> findTop40ByOrderByIdDesc();

    /** Everything that happened to one physical copy, oldest first (the "journey" in the Book Passport). */
    List<EventRecord> findByCopyIdOrderByOccurredAtAscIdAsc(Long copyId);

    boolean existsByEventId(String eventId);
}
