package com.group6.pagetrail.data.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/** One borrowing of one physical copy by one member. */
@Entity
@Table(name = "loans", indexes = {
        @Index(name = "idx_loan_member_status", columnList = "member_id, status"),
        @Index(name = "idx_loan_status_due", columnList = "status, due_at"),
        @Index(name = "idx_loan_copy", columnList = "copy_id")
})
public class Loan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "copy_id", nullable = false)
    private BookCopy copy;

    @ManyToOne(optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @Column(name = "loaned_at", nullable = false, updatable = false)
    private Instant loanedAt;

    @Column(name = "due_at", nullable = false)
    private Instant dueAt;

    @Column(name = "returned_at")
    private Instant returnedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LoanStatus status = LoanStatus.ACTIVE;

    @Column(name = "renew_count", nullable = false)
    private int renewCount;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal fine = BigDecimal.ZERO;

    /** The due date for which the "due soon" reminder was already sent, so it is never sent twice. */
    @Column(name = "due_soon_notified_for")
    private Instant dueSoonNotifiedFor;

    /** Required by Hibernate. */
    protected Loan() { }

    public Loan(BookCopy copy, Member member, Instant loanedAt, Instant dueAt) {
        this.copy = copy;
        this.member = member;
        this.loanedAt = micros(loanedAt);
        this.dueAt = micros(dueAt);
    }

    /** A loan is open while the member still has the book. */
    public boolean isOpen() {
        return status == LoanStatus.ACTIVE || status == LoanStatus.OVERDUE;
    }

    public void incrementRenewCount() { renewCount++; }

    /**
     * The database stores time with microsecond precision. Rounding here keeps the value in memory equal to
     * the value that will be read back, so comparisons such as dueAt.equals(dueSoonNotifiedFor) are reliable.
     */
    private static Instant micros(Instant t) {
        return t == null ? null : t.truncatedTo(ChronoUnit.MICROS);
    }

    public Long getId() { return id; }
    public BookCopy getCopy() { return copy; }
    public Member getMember() { return member; }
    public Instant getLoanedAt() { return loanedAt; }
    public Instant getDueAt() { return dueAt; }
    public Instant getReturnedAt() { return returnedAt; }
    public LoanStatus getStatus() { return status; }
    public int getRenewCount() { return renewCount; }
    public BigDecimal getFine() { return fine; }
    public Instant getDueSoonNotifiedFor() { return dueSoonNotifiedFor; }

    public void setDueAt(Instant dueAt) { this.dueAt = micros(dueAt); }
    public void setReturnedAt(Instant returnedAt) { this.returnedAt = micros(returnedAt); }
    public void setStatus(LoanStatus status) { this.status = status; }
    public void setFine(BigDecimal fine) { this.fine = fine; }
    public void setDueSoonNotifiedFor(Instant dueSoonNotifiedFor) { this.dueSoonNotifiedFor = micros(dueSoonNotifiedFor); }
}
