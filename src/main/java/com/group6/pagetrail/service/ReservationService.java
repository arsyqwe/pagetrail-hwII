package com.group6.pagetrail.service;

import com.group6.pagetrail.api.dto.ReservationDto;
import com.group6.pagetrail.data.entity.*;
import com.group6.pagetrail.data.repository.BookCopyRepository;
import com.group6.pagetrail.data.repository.LoanRepository;
import com.group6.pagetrail.data.repository.ReservationRepository;
import com.group6.pagetrail.messaging.EventPublisher;
import com.group6.pagetrail.messaging.LibraryEvent;
import com.group6.pagetrail.messaging.RoutingKeys;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;

@Service
public class ReservationService {

    private static final EnumSet<ReservationStatus> LIVE = EnumSet.of(ReservationStatus.WAITING, ReservationStatus.READY);

    private final ReservationRepository reservations;
    private final BookCopyRepository copies;
    private final LoanRepository loans;
    private final MemberService memberService;
    private final BookService bookService;
    private final EventPublisher publisher;

    public ReservationService(ReservationRepository reservations, BookCopyRepository copies, LoanRepository loans,
                              MemberService memberService, BookService bookService, EventPublisher publisher) {
        this.reservations = reservations;
        this.copies = copies;
        this.loans = loans;
        this.memberService = memberService;
        this.bookService = bookService;
        this.publisher = publisher;
    }

    @Transactional(readOnly = true)
    public List<ReservationDto> listLive() {
        return reservations.findByStatusInOrderByCreatedAtAsc(LIVE).stream().map(ReservationDto::from).toList();
    }

    @Transactional(readOnly = true)
    public List<ReservationDto> waitlist(Long bookId) {
        bookService.find(bookId);
        return reservations.findByBookIdAndStatusInOrderByCreatedAtAsc(bookId, LIVE).stream().map(ReservationDto::from).toList();
    }

    @Transactional
    public ReservationDto create(Long memberId, Long bookId) {
        Member member = memberService.find(memberId);
        Book book = bookService.find(bookId);
        if (copies.countByBookIdAndStatus(bookId, CopyStatus.AVAILABLE) > 0) {
            throw LibraryException.conflict("COPIES_AVAILABLE",
                    "“" + book.getTitle() + "” has copies on the shelf — borrow it directly instead of reserving");
        }
        if (loans.memberHoldsBook(memberId, bookId, EnumSet.of(LoanStatus.ACTIVE, LoanStatus.OVERDUE))) {
            throw LibraryException.conflict("ALREADY_BORROWED", member.getFullName() + " already has this book");
        }
        if (reservations.existsByBookIdAndMemberIdAndStatusIn(bookId, memberId, LIVE)) {
            throw LibraryException.conflict("ALREADY_IN_WAITLIST", member.getFullName() + " is already in the waitlist");
        }
        Reservation r = reservations.save(new Reservation(book, member));
        long position = reservations.countByBookIdAndStatus(bookId, ReservationStatus.WAITING);
        publisher.publish(LibraryEvent.of(RoutingKeys.RESERVATION_CREATED).book(bookId).member(memberId).reservation(r.getId())
                .summary(member.getFullName() + " joined the waitlist for “" + book.getTitle() + "” at position " + position)
                .put("title", book.getTitle()).put("position", position).build());
        return ReservationDto.from(r);
    }

    @Transactional
    public ReservationDto cancel(Long id) {
        Reservation r = reservations.findById(id).orElseThrow(() -> LibraryException.notFound("Reservation", id));
        if (!LIVE.contains(r.getStatus())) {
            throw LibraryException.conflict("RESERVATION_CLOSED", "Reservation #" + id + " is already " + r.getStatus());
        }
        Long releasedCopy = null;
        if (r.getStatus() == ReservationStatus.READY && r.getHoldCopy() != null) {
            r.getHoldCopy().setStatus(CopyStatus.SHELVING);  // waitlist consumer will pass it on
            releasedCopy = r.getHoldCopy().getId();
        }
        r.setStatus(ReservationStatus.CANCELLED);
        publisher.publish(LibraryEvent.of(RoutingKeys.RESERVATION_CANCELLED).book(r.getBook().getId()).copy(releasedCopy)
                .member(r.getMember().getId()).reservation(r.getId())
                .summary(r.getMember().getFullName() + " left the waitlist for “" + r.getBook().getTitle() + "”")
                .put("title", r.getBook().getTitle()).build());
        return ReservationDto.from(r);
    }
}
