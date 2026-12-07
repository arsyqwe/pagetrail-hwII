package com.group6.pagetrail.data.entity;

import jakarta.persistence.*;

/** One physical item of a book, identified by its barcode (e.g. PT-0002-01). */
@Entity
@Table(name = "book_copies", indexes = @Index(name = "idx_copy_book_status", columnList = "book_id, status"))
public class BookCopy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "book_id", nullable = false)
    private Book book;

    @Column(nullable = false, unique = true, length = 20)
    private String barcode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CopyStatus status = CopyStatus.AVAILABLE;

    @Column(name = "times_borrowed", nullable = false)
    private int timesBorrowed;

    /**
     * Optimistic locking: Hibernate adds "WHERE version = ?" to every UPDATE. If two requests change the
     * same copy at the same time, the second one fails instead of silently overwriting the first.
     */
    @Version
    private Long version;

    /** Required by Hibernate. */
    protected BookCopy() { }

    /** Use {@link Book#addCopy(String)} to create copies, so both sides of the relation stay in sync. */
    BookCopy(Book book, String barcode) {
        this.book = book;
        this.barcode = barcode;
    }

    public void incrementTimesBorrowed() { timesBorrowed++; }

    public Long getId() { return id; }
    public Book getBook() { return book; }
    public String getBarcode() { return barcode; }
    public CopyStatus getStatus() { return status; }
    public int getTimesBorrowed() { return timesBorrowed; }
    public Long getVersion() { return version; }

    public void setStatus(CopyStatus status) { this.status = status; }
}
