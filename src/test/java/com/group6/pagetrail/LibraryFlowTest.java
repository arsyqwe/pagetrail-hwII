package com.group6.pagetrail;

import com.group6.pagetrail.api.dto.*;
import com.group6.pagetrail.data.entity.*;
import com.group6.pagetrail.data.repository.*;
import com.group6.pagetrail.messaging.LibraryEvent;
import com.group6.pagetrail.messaging.RabbitConfig;
import com.group6.pagetrail.messaging.RoutingKeys;
import com.group6.pagetrail.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Integration tests across the three layers: services (API logic) + Hibernate/H2 (data layer) +
 * message producers/consumers (RabbitTemplate is mocked, consumers are invoked directly).
 */
@SpringBootTest
@ActiveProfiles("test")
class LibraryFlowTest {

    @MockitoBean RabbitTemplate rabbitTemplate;

    @Autowired BookService bookService;
    @Autowired MemberService memberService;
    @Autowired LoanService loanService;
    @Autowired ReservationService reservationService;
    @Autowired WaitlistService waitlistService;
    @Autowired TrustService trustService;
    @Autowired NotificationService notificationService;
    @Autowired BookCopyRepository copies;
    @Autowired MemberRepository memberRepo;
    @Autowired LoanRepository loanRepo;
    @Autowired ReservationRepository reservationRepo;
    @Autowired NotificationRepository notificationRepo;

    private static int seq = 0;
    private BookDto book;
    private MemberDto ayse, mehmet;

    @BeforeEach
    void setUp() {
        seq++;
        book = bookService.create(new BookRequest("978000000%04d".formatted(seq) .substring(0, 13), "Test Book " + seq,
                "Author", "Test", 2020, 1));
        ayse = memberService.create(new MemberRequest("Ayşe Test", "ayse" + seq + "@test.com"));
        mehmet = memberService.create(new MemberRequest("Mehmet Test", "mehmet" + seq + "@test.com"));
        clearInvocations(rabbitTemplate);
    }

    @Test
    void borrowPublishesLoanCreatedAndSchedulesTwoTimers() {
        LoanDto loan = loanService.borrow(ayse.id(), book.id());

        assertThat(loan.status()).isEqualTo("ACTIVE");
        assertThat(copies.findById(loan.copyId()).orElseThrow().getStatus()).isEqualTo(CopyStatus.ON_LOAN);
        ArgumentCaptor<Object> msg = ArgumentCaptor.forClass(Object.class);
        verify(rabbitTemplate).convertAndSend(eq(RabbitConfig.EVENTS_EXCHANGE), eq(RoutingKeys.LOAN_CREATED), msg.capture());
        assertThat(((LibraryEvent) msg.getValue()).loanId()).isEqualTo(loan.id());
        verify(rabbitTemplate).convertAndSend(eq(""), eq(RabbitConfig.Q_DELAY_DUE_SOON), any(Object.class), any(org.springframework.amqp.core.MessagePostProcessor.class));
        verify(rabbitTemplate).convertAndSend(eq(""), eq(RabbitConfig.Q_DELAY_DUE), any(Object.class), any(org.springframework.amqp.core.MessagePostProcessor.class));
    }

    @Test
    void noCopyLeftGivesConflictAndWaitlistGetsReturnedCopy() {
        LoanDto loan = loanService.borrow(ayse.id(), book.id());

        assertThatThrownBy(() -> loanService.borrow(mehmet.id(), book.id()))
                .isInstanceOf(LibraryException.class)
                .satisfies(e -> assertThat(((LibraryException) e).getCode()).isEqualTo("NO_COPY_AVAILABLE"));

        ReservationDto r = reservationService.create(mehmet.id(), book.id());
        loanService.returnLoan(loan.id());
        assertThat(copies.findById(loan.copyId()).orElseThrow().getStatus()).isEqualTo(CopyStatus.SHELVING);

        waitlistService.dispatchCopy(loan.copyId());   // what the q.waitlist consumer does

        assertThat(copies.findById(loan.copyId()).orElseThrow().getStatus()).isEqualTo(CopyStatus.ON_HOLD);
        assertThat(reservationRepo.findById(r.id()).orElseThrow().getStatus()).isEqualTo(ReservationStatus.READY);
        // the 2-day hold timer has its own delay queue, so it is never stuck behind a 14-day loan timer
        verify(rabbitTemplate).convertAndSend(eq(""), eq(RabbitConfig.Q_DELAY_HOLD), any(Object.class), any(org.springframework.amqp.core.MessagePostProcessor.class));

        LoanDto pickedUp = loanService.borrow(mehmet.id(), book.id());
        assertThat(pickedUp.copyId()).isEqualTo(loan.copyId());
        assertThat(reservationRepo.findById(r.id()).orElseThrow().getStatus()).isEqualTo(ReservationStatus.FULFILLED);
    }

    @Test
    void returnedCopyGoesBackToShelfWhenNobodyWaits() {
        LoanDto loan = loanService.borrow(ayse.id(), book.id());
        loanService.returnLoan(loan.id());
        waitlistService.dispatchCopy(loan.copyId());
        assertThat(copies.findById(loan.copyId()).orElseThrow().getStatus()).isEqualTo(CopyStatus.AVAILABLE);
    }

    @Test
    void lateReturnIsFinedAndOverdueTimerMarksLoan() throws Exception {
        LoanDto loan = loanService.borrow(ayse.id(), book.id());
        Loan entity = loanRepo.findById(loan.id()).orElseThrow();
        entity.setDueAt(Instant.now().minusSeconds(3));   // 1 library day = 1 s in tests → 3 days late
        loanRepo.save(entity);

        loanService.onDueTimer(loan.id());
        assertThat(loanRepo.findById(loan.id()).orElseThrow().getStatus()).isEqualTo(LoanStatus.OVERDUE);

        assertThatThrownBy(() -> loanService.renew(loan.id())).isInstanceOf(LibraryException.class);

        LoanDto returned = loanService.returnLoan(loan.id());
        assertThat(returned.fine()).isGreaterThanOrEqualTo(new BigDecimal("7.50"));
    }

    @Test
    void loanLimitDependsOnTier() {
        Member m = memberRepo.findById(ayse.id()).orElseThrow();
        m.setTrustScore(10);                       // BRONZE → limit 1
        memberRepo.save(m);
        BookDto second = bookService.create(new BookRequest("97811111%05d".formatted(seq), "Second " + seq, "A", "T", 2000, 1));

        loanService.borrow(ayse.id(), book.id());
        assertThatThrownBy(() -> loanService.borrow(ayse.id(), second.id()))
                .isInstanceOf(LibraryException.class)
                .satisfies(e -> {
                    assertThat(((LibraryException) e).getCode()).isEqualTo("LOAN_LIMIT_REACHED");
                    assertThat(((LibraryException) e).getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
                });
    }

    @Test
    void trustConsumerIsIdempotentAndPublishesTierChange() {
        LibraryEvent onTime = LibraryEvent.of(RoutingKeys.LOAN_RETURNED).member(ayse.id()).put("daysLate", 0).build();
        trustService.onReturned(onTime);
        trustService.onReturned(onTime);           // duplicate delivery must be ignored
        assertThat(memberRepo.findById(ayse.id()).orElseThrow().getTrustScore()).isEqualTo(Member.INITIAL_TRUST + 5);

        Member m = memberRepo.findById(ayse.id()).orElseThrow();
        m.setTrustScore(45);
        memberRepo.save(m);
        clearInvocations(rabbitTemplate);
        trustService.onOverdue(LibraryEvent.of(RoutingKeys.LOAN_OVERDUE).member(ayse.id()).build()); // 45 → 35
        verify(rabbitTemplate).convertAndSend(eq(RabbitConfig.EVENTS_EXCHANGE), eq(RoutingKeys.MEMBER_TIER_CHANGED), any(Object.class));
    }

    @Test
    void notificationConsumerStoresOnceAndRejectsUnknownMember() {
        LibraryEvent e = LibraryEvent.of(RoutingKeys.RESERVATION_CREATED).member(ayse.id())
                .put("title", "X").put("position", 1).build();
        notificationService.handle(e);
        notificationService.handle(e);
        assertThat(notificationRepo.findTop30ByMemberIdOrderByCreatedAtDesc(ayse.id())).hasSize(1);

        LibraryEvent poison = LibraryEvent.of(RoutingKeys.LOAN_CREATED).member(-1L).build();
        assertThatThrownBy(() -> notificationService.handle(poison)).isInstanceOf(AmqpRejectAndDontRequeueException.class);
    }

    @Test
    void trustDeltaRules() {
        assertThat(TrustService.deltaForReturn(0)).isEqualTo(5);
        assertThat(TrustService.deltaForReturn(2)).isEqualTo(-6);
        assertThat(TrustService.deltaForReturn(30)).isEqualTo(-20);
        assertThat(Tier.fromScore(85)).isEqualTo(Tier.GOLD);
        assertThat(Tier.fromScore(39)).isEqualTo(Tier.BRONZE);
        assertThat(List.of(Tier.values())).extracting(Tier::loanLimit).containsExactly(1, 3, 5);
    }
}
