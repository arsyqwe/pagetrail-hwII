package com.group6.pagetrail.data.entity;

import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.List;

/** A title in the catalogue. The physical items on the shelf are its {@link BookCopy} objects. */
@Entity
@Table(name = "books")
public class Book {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 13)
    private String isbn;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 120)
    private String author;

    @Column(length = 60)
    private String genre;

    @Column(name = "published_year")
    private Integer publishedYear;

    /** One book has many copies. Copies are saved and deleted together with their book (cascade). */
    @OneToMany(mappedBy = "book", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<BookCopy> copies = new ArrayList<>();

    /** Required by Hibernate. */
    protected Book() { }

    public Book(String isbn, String title, String author, String genre, Integer publishedYear) {
        this.isbn = isbn;
        this.title = title;
        this.author = author;
        this.genre = genre;
        this.publishedYear = publishedYear;
    }

    /** Adds a new physical copy to this book. It is inserted when the book is saved or flushed. */
    public BookCopy addCopy(String barcode) {
        BookCopy copy = new BookCopy(this, barcode);
        copies.add(copy);
        return copy;
    }

    public Long getId() { return id; }
    public String getIsbn() { return isbn; }
    public String getTitle() { return title; }
    public String getAuthor() { return author; }
    public String getGenre() { return genre; }
    public Integer getPublishedYear() { return publishedYear; }
    public List<BookCopy> getCopies() { return copies; }

    public void setIsbn(String isbn) { this.isbn = isbn; }
    public void setTitle(String title) { this.title = title; }
    public void setAuthor(String author) { this.author = author; }
    public void setGenre(String genre) { this.genre = genre; }
    public void setPublishedYear(Integer publishedYear) { this.publishedYear = publishedYear; }
}
