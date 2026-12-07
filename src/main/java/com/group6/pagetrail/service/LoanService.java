package com.group6.pagetrail.service;

import com.group6.pagetrail.api.dto.LoanDto;
import com.group6.pagetrail.config.LibraryProperties;
import com.group6.pagetrail.data.entity.*;
import com.group6.pagetrail.data.repository.*;
import com.group6.pagetrail.messaging.EventPublisher;
import com.group6.pagetrail.messaging.LibraryEvent;
import com.group6.pagetrail.messaging.RoutingKeys;
import com.group6.pagetrail.messaging.TimerMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;

@Service
public class LoanService {

    private static final Logger log = LoggerFactory.getLogger(LoanService.class);
    private static final EnumSet<LoanStatus> OPEN = EnumSet.of(LoanStatus.ACTIVE, LoanStatus.OVERDUE);
    /** The "due soon" reminder is sent this many library days before the due date. */
    private static final double REMINDER_DAYS_BEFORE = 2;
    private static final Duration TOLERANCE = Duration.ofMillis(500);

    private final LoanRepository loans;
    private final BookCopyRepository copies;
    private final ReservationRepository reservations;
    private final MemberService memberService;
    private final BookService bookService;
    private final EventPublisher publisher;
    private final LibraryProperties props;

    public LoanService(LoanRepository loans, BookCopyRepository copies, ReservationRepository reservations,
                       MemberService memberService, BookService bookService, EventPublisher publisher,
                       LibraryProperties props) {
        this.loans = loans;
        this.copies = copies;
        this.reservations = reservations;
        this.memberService = memberService;
        this.bookService = bookService;
        this.publisher = publisher;
        this.props = props;
    }

    @Transactional(readOnly = true)
    public List<LoanDto> list(String status) {
        if (status == null || status.isBlank()) {
            return loans.findTop50ByOrderByLoanedAtDesc().stream().map(LoanDto::from).toList();
        }
        EnumSet<LoanStatus> statuses = "OPEN".equalsIgnoreCase(status) ? OPEN : EnumSet.of(parse(status));
        return loans.findByStatusInOrderByDueAtAsc(statuses).stream().map(LoanDto::from).toList();
    }

    @Transactional(readOnly = true)
    public LoanDto get(Long id) { return LoanDto.from(find(id)); }

    /**
     * Borrow a book. The service picks the physical copy itself: the member's own hold copy if they were
     * first in the waitlist, otherwise the least-used available copy (spreads wear across copies).
     */
    @Transactional
    public LoanDto borrow(Long memberId, Long bookId) {
        Member member = memberService.find(memberId);
        if (!member.isActive()) {
            throw LibraryException.rule("MEMBER_INACTIVE", member.getFullName() + "'s membership is not active");
        }
        if (loans.existsByMemberIdAndStatus(memberId, LoanStatus.OVERDUE)) {
            throw LibraryException.rule("HAS_OVERDUE_LOANS",
                    member.getFullName() + " has overdue books. They must be returned before borrowing again");
        }
        long open = loans.countByMemberIdAndStatusIn(memberId, OPEN);
        Tier tier = member.getTier();
        if (open >= tier.loanLimit()) {
            throw LibraryException.rule("LOAN_LIMIT_REACHED", "%s is %s tier (trust %d) and may hold %d book(s) at a time"
                    .formatted(member.getFullName(), tier, member.getTrustScore(), tier.loanLimit()));
        }
        Book book = bookService.find(bookId);
        if (loans.memberHoldsBook(memberId, bookId, OPEN)) {
            throw LibraryException.conflict("ALREADY_BORROWED", member.getFullName() + " already has “" + book.getTitle() + "”");
        }

        BookCopy copy;
        Optional<Reservation> hold = reservations.findFirstByBookIdAndMemberIdAndStatus(bookId, memberId, ReservationStatus.READY);
        if (hold.isPresent()) {
            Reservation r = hold.get();
            copy = r.getHoldCopy();
            r.setStatus(ReservationStatus.FULFILLED);
            publisher.publish(LibraryEvent.of(RoutingKeys.RESERVATION_FULFILLED).book(bookId).copy(copy.getId())
                    .member(memberId).reservation(r.getId())
                    .summary(member.getFullName() + " picked up the held copy " + copy.getBarcode())
                    .put("title", book.getTitle()).build());
        } else {
            copy = copies.findFirstByBookIdAndStatusOrderByTimesBorrowedAscIdAsc(bookId, CopyStatus.AVAILABLE)
                    .orElseThrow(() -> LibraryException.conflict("NO_COPY_AVAILABLE",
                            "All copies of “" + book.getTitle() + "” are out. Join the waitlist with POST /api/v1/reservations"));
            // If the member was waiting in line and a copy is on the shelf anyway, close their reservation.
            reservations.findFirstByBookIdAndMemberIdAndStatus(bookId, memberId, ReservationStatus.WAITING)
                    .ifPresent(r -> r.setStatus(ReservationStatus.FULFILLED));
        }

        copy.setStatus(CopyStatus.ON_LOAN);
        copy.incrementTimesBorrowed();
        Instant now = Instant.now();
        Loan loan = loans.save(new Loan(copy, member, now, now.plus(props.days(props.loanDays()))));

        publisher.publish(LibraryEvent.of(RoutingKeys.LOAN_CREATED).book(bookId).copy(copy.getId()).member(memberId)
                .loan(loan.getId())
                .summary(member.getFullName() + " borrowed “" + book.getTitle() + "” (" + copy.getBarcode() + ")")
                .put("title", book.getTitle()).put("barcode", copy.getBarcode()).put("dueAt", loan.getDueAt().toString())
                .build());
        publisher.scheduleTimer(TimerMessage.Kind.LOAN_DUE_SOON, loan.getId(), dueSoonAt(loan));
        publisher.scheduleTimer(TimerMessage.Kind.LOAN_DUE, loan.getId(), loan.getDueAt());
        return LoanDto.from(loan);
    }

    /**
     * Return a book. The fine is calculated here, but the copy is NOT put back on the shelf by this
     * request: it goes to SHELVING and the waitlist consumer decides its next destination asynchronously.
     */
    @Transactional
    public LoanDto returnLoan(Long loanId) {
        Loan loan = find(loanId);
        if (!loan.isOpen()) {
            throw LibraryException.conflict("ALREADY_RETURNED", "Loan #" + loanId + " was already returned");
        }
        Instant now = Instant.now();
        long daysLate = daysLate(loan.getDueAt(), now);
        BigDecimal fine = props.finePerDay().multiply(BigDecimal.valueOf(daysLate));

        loan.setReturnedAt(now);
        loan.setStatus(LoanStatus.RETURNED);
        loan.setFine(fine);
        BookCopy copy = loan.getCopy();
        copy.setStatus(CopyStatus.SHELVING);

        Book book = copy.getBook();
        publisher.publish(LibraryEvent.of(RoutingKeys.LOAN_RETURNED).book(book.getId()).copy(copy.getId())
                .member(loan.getMember().getId()).loan(loan.getId())
                .summary(loan.getMember().getFullName() + " returned “" + book.getTitle() + "”"
                        + (daysLate > 0 ? " " + daysLate + " day(s) late, fine " + fine + " TL" : " on time"))
                .put("title", book.getTitle()).put("barcode", copy.getBarcode())
                .put("daysLate", daysLate).put("fine", fine.toPlainString())
                .build());
        return LoanDto.from(loan);
    }

    @Transactional
    public LoanDto renew(Long loanId) {
        Loan loan = find(loanId);
        if (loan.getStatus() == LoanStatus.OVERDUE) {
            throw LibraryException.rule("LOAN_OVERDUE", "Overdue loans cannot be renewed");
        }
        if (loan.getStatus() != LoanStatus.ACTIVE) {
            throw LibraryException.conflict("ALREADY_RETURNED", "Loan #" + loanId + " is already closed");
        }
        if (loan.getRenewCount() >= props.maxRenewals()) {
            throw LibraryException.rule("RENEWAL_LIMIT", "A loan can be renewed at most " + props.maxRenewals() + " times");
        }
        Book book = loan.getCopy().getBook();
        if (reservations.existsByBookIdAndStatus(book.getId(), ReservationStatus.WAITING)) {
            throw LibraryException.rule("BOOK_IN_DEMAND",
                    "Other members are waiting for “" + book.getTitle() + "”, so it cannot be renewed");
        }
        loan.setDueAt(loan.getDueAt().plus(props.days(props.loanDays())));
        loan.incrementRenewCount();
        // No new timers: the already-scheduled timers re-check the new due date and reschedule themselves.
        publisher.publish(LibraryEvent.of(RoutingKeys.LOAN_RENEWED).book(book.getId()).copy(loan.getCopy().getId())
                .member(loan.getMember().getId()).loan(loan.getId())
                .summary(loan.getMember().getFullName() + " renewed “" + book.getTitle() + "” (" + loan.getRenewCount()
                        + "/" + props.maxRenewals() + ")")
                .put("title", book.getTitle()).put("dueAt", loan.getDueAt().toString()).build());
        return LoanDto.from(loan);
    }

    // ---------------- timer callbacks (called by TimerListener) ----------------

    @Transactional
    public void onDueSoonTimer(Long loanId) {
        Loan loan = loans.findById(loanId).orElse(null);
        if (loan == null || loan.getStatus() != LoanStatus.ACTIVE) return;
        Instant target = dueSoonAt(loan);
        if (Instant.now().plus(TOLERANCE).isBefore(target)) {          // loan was renewed → wait again
            publisher.scheduleTimer(TimerMessage.Kind.LOAN_DUE_SOON, loanId, target);
            return;
        }
        if (loan.getDueAt().equals(loan.getDueSoonNotifiedFor())) return;
        loan.setDueSoonNotifiedFor(loan.getDueAt());
        Book book = loan.getCopy().getBook();
        publisher.publish(LibraryEvent.of(RoutingKeys.LOAN_DUE_SOON).book(book.getId()).copy(loan.getCopy().getId())
                .member(loan.getMember().getId()).loan(loanId)
                .summary("Reminder: “" + book.getTitle() + "” is due soon for " + loan.getMember().getFullName())
                .put("title", book.getTitle()).put("dueAt", loan.getDueAt().toString()).build());
    }

    @Transactional
    public void onDueTimer(Long loanId) {
        Loan loan = loans.findById(loanId).orElse(null);
        if (loan == null || loan.getStatus() != LoanStatus.ACTIVE) return;
        if (Instant.now().plus(TOLERANCE).isBefore(loan.getDueAt())) {
            publisher.scheduleTimer(TimerMessage.Kind.LOAN_DUE, loanId, loan.getDueAt());
            return;
        }
        loan.setStatus(LoanStatus.OVERDUE);
        Book book = loan.getCopy().getBook();
        log.info("Loan #{} is now OVERDUE", loanId);
        publisher.publish(LibraryEvent.of(RoutingKeys.LOAN_OVERDUE).book(book.getId()).copy(loan.getCopy().getId())
                .member(loan.getMember().getId()).loan(loanId)
                .summary("“" + book.getTitle() + "” is OVERDUE for " + loan.getMember().getFullName())
                .put("title", book.getTitle()).put("dueAt", loan.getDueAt().toString()).build());
    }

    // ---------------- helpers ----------------

    long daysLate(Instant dueAt, Instant returnedAt) {
        long lateMs = Duration.between(dueAt, returnedAt).toMillis();
        if (lateMs <= 0) return 0;
        long dayMs = props.secondsPerDay() * 1000;
        return (lateMs + dayMs - 1) / dayMs; // started days count as full days
    }

    private Instant dueSoonAt(Loan loan) {
        return loan.getDueAt().minus(props.days(REMINDER_DAYS_BEFORE));
    }

    private Loan find(Long id) {
        return loans.findById(id).orElseThrow(() -> LibraryException.notFound("Loan", id));
    }

    private static LoanStatus parse(String s) {
        try {
            return LoanStatus.valueOf(s.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw LibraryException.rule("INVALID_STATUS", "Status must be one of ACTIVE, OVERDUE, RETURNED, OPEN");
        }
    }
}
