package com.group6.pagetrail.data.repository;

import com.group6.pagetrail.data.entity.Reservation;
import com.group6.pagetrail.data.entity.ReservationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    List<Reservation> findByStatusInOrderByCreatedAtAsc(Collection<ReservationStatus> statuses);

    List<Reservation> findByBookIdAndStatusInOrderByCreatedAtAsc(Long bookId, Collection<ReservationStatus> statuses);

    Optional<Reservation> findFirstByBookIdAndMemberIdAndStatus(Long bookId, Long memberId, ReservationStatus status);

    /** First in line for a book (first come, first served). */
    Optional<Reservation> findFirstByBookIdAndStatusOrderByCreatedAtAscIdAsc(Long bookId, ReservationStatus status);

    boolean existsByBookIdAndMemberIdAndStatusIn(Long bookId, Long memberId, Collection<ReservationStatus> statuses);

    boolean existsByBookIdAndStatus(Long bookId, ReservationStatus status);

    long countByBookIdAndStatus(Long bookId, ReservationStatus status);

    long countByStatus(ReservationStatus status);
}
