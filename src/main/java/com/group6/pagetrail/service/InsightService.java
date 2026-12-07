package com.group6.pagetrail.service;

import com.group6.pagetrail.api.dto.*;
import com.group6.pagetrail.config.LibraryProperties;
import com.group6.pagetrail.data.entity.*;
import com.group6.pagetrail.data.repository.*;
import com.group6.pagetrail.messaging.SseHub;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** Read-only views: dashboard numbers, recent events and the Book Passport. */
@Service
public class InsightService {

    private final BookRepository books;
    private final BookCopyRepository copies;
    private final MemberRepository members;
    private final LoanRepository loans;
    private final ReservationRepository reservations;
    private final EventRecordRepository events;
    private final SseHub sseHub;
    private final LibraryProperties props;

    public InsightService(BookRepository books, BookCopyRepository copies, MemberRepository members,
                          LoanRepository loans, ReservationRepository reservations, EventRecordRepository events,
                          SseHub sseHub, LibraryProperties props) {
        this.books = books;
        this.copies = copies;
        this.members = members;
        this.loans = loans;
        this.reservations = reservations;
        this.events = events;
        this.sseHub = sseHub;
        this.props = props;
    }

    @Transactional(readOnly = true)
    public StatsDto stats() {
        return new StatsDto(books.count(), copies.count(), copies.countByStatus(CopyStatus.AVAILABLE), members.count(),
                loans.countByStatus(LoanStatus.ACTIVE), loans.countByStatus(LoanStatus.OVERDUE),
                reservations.countByStatus(ReservationStatus.WAITING), reservations.countByStatus(ReservationStatus.READY),
                sseHub.clients(), props.secondsPerDay());
    }

    @Transactional(readOnly = true)
    public List<EventDto> recentEvents() {
        return events.findTop40ByOrderByIdDesc().stream().map(EventDto::from).toList();
    }

    @Transactional(readOnly = true)
    public PassportDto passport(Long copyId) {
        BookCopy copy = copies.findById(copyId).orElseThrow(() -> LibraryException.notFound("Copy", copyId));
        List<Loan> history = loans.findByCopyIdOrderByLoanedAtAsc(copyId);
        int readers = (int) history.stream().map(l -> l.getMember().getId()).distinct().count();
        long ms = history.stream().mapToLong(l -> Duration.between(l.getLoanedAt(),
                l.getReturnedAt() != null ? l.getReturnedAt() : Instant.now()).toMillis()).sum();
        long daysOnLoan = ms / (props.secondsPerDay() * 1000);
        return new PassportDto(CopyDto.from(copy), copy.getBook().getId(), copy.getBook().getTitle(),
                copy.getBook().getAuthor(), readers, daysOnLoan,
                history.stream().map(LoanDto::from).toList(),
                events.findByCopyIdOrderByOccurredAtAscIdAsc(copyId).stream().map(EventDto::from).toList());
    }
}
