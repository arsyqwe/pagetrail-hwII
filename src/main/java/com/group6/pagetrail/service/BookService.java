package com.group6.pagetrail.service;

import com.group6.pagetrail.api.dto.*;
import com.group6.pagetrail.data.entity.*;
import com.group6.pagetrail.data.repository.*;
import com.group6.pagetrail.messaging.EventPublisher;
import com.group6.pagetrail.messaging.LibraryEvent;
import com.group6.pagetrail.messaging.RoutingKeys;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class BookService {

    private final BookRepository books;
    private final BookCopyRepository copies;
    private final ReservationRepository reservations;
    private final LoanRepository loans;
    private final EventPublisher publisher;

    public BookService(BookRepository books, BookCopyRepository copies, ReservationRepository reservations,
                       LoanRepository loans, EventPublisher publisher) {
        this.books = books;
        this.copies = copies;
        this.reservations = reservations;
        this.loans = loans;
        this.publisher = publisher;
    }

    @Transactional(readOnly = true)
    public Page<BookDto> search(String q, String genre, int page, int size) {
        String query = (q == null || q.isBlank()) ? null : q.trim();
        String g = (genre == null || genre.isBlank()) ? null : genre.trim();
        return books.search(query, g, PageRequest.of(page, size, Sort.by("title"))).map(b -> toDto(b, false));
    }

    @Transactional(readOnly = true)
    public BookDto get(Long id) {
        return toDto(find(id), true);
    }

    @Transactional(readOnly = true)
    public List<String> genres() { return books.findGenres(); }

    @Transactional
    public BookDto create(BookRequest req) {
        if (books.existsByIsbn(req.isbn())) {
            throw LibraryException.conflict("DUPLICATE_ISBN", "A book with ISBN " + req.isbn() + " already exists");
        }
        Book book = books.save(new Book(req.isbn(), req.title().trim(), req.author().trim(), blankToNull(req.genre()),
                req.publishedYear()));
        int n = req.initialCopies() == null ? 1 : req.initialCopies();
        for (int i = 0; i < n; i++) book.addCopy(barcode(book, i + 1));
        books.save(book);
        publisher.publish(LibraryEvent.of(RoutingKeys.BOOK_CREATED).book(book.getId())
                .summary("New book catalogued: “" + book.getTitle() + "” with " + n + " copies")
                .put("title", book.getTitle()).build());
        return toDto(book, true);
    }

    @Transactional
    public BookDto update(Long id, BookRequest req) {
        Book book = find(id);
        if (!book.getIsbn().equals(req.isbn()) && books.existsByIsbn(req.isbn())) {
            throw LibraryException.conflict("DUPLICATE_ISBN", "A book with ISBN " + req.isbn() + " already exists");
        }
        book.setIsbn(req.isbn());
        book.setTitle(req.title().trim());
        book.setAuthor(req.author().trim());
        book.setGenre(blankToNull(req.genre()));
        book.setPublishedYear(req.publishedYear());
        return toDto(book, true);
    }

    @Transactional
    public void delete(Long id) {
        Book book = find(id);
        if (loans.existsByCopyBookId(id)) {
            throw LibraryException.conflict("BOOK_HAS_HISTORY",
                    "“" + book.getTitle() + "” has lending history and cannot be deleted");
        }
        books.delete(book);
    }

    /**
     * New copies start in SHELVING state and a "copy.added" event is published for each. The waitlist
     * consumer then hands them to people who are waiting, or puts them on the shelf.
     */
    @Transactional
    public BookDto addCopies(Long id, int count) {
        Book book = find(id);
        int start = book.getCopies().size();
        for (int i = 0; i < count; i++) {
            BookCopy copy = book.addCopy(barcode(book, start + i + 1));
            copy.setStatus(CopyStatus.SHELVING);
        }
        books.saveAndFlush(book);
        for (BookCopy c : book.getCopies().subList(start, book.getCopies().size())) {
            publisher.publish(LibraryEvent.of(RoutingKeys.COPY_ADDED).book(book.getId()).copy(c.getId())
                    .summary("Copy " + c.getBarcode() + " of “" + book.getTitle() + "” added to the collection")
                    .put("title", book.getTitle()).put("barcode", c.getBarcode()).build());
        }
        return toDto(book, true);
    }

    Book find(Long id) {
        return books.findById(id).orElseThrow(() -> LibraryException.notFound("Book", id));
    }

    private BookDto toDto(Book b, boolean withCopies) {
        long total = 0, available = 0;
        for (BookCopyRepository.StatusCount sc : copies.countByStatusForBook(b.getId())) {
            total += sc.getTotal();
            if (sc.getStatus() == CopyStatus.AVAILABLE) available = sc.getTotal();
        }
        long waiting = reservations.countByBookIdAndStatus(b.getId(), ReservationStatus.WAITING);
        List<CopyDto> copyDtos = withCopies ? b.getCopies().stream().map(CopyDto::from).toList() : null;
        return new BookDto(b.getId(), b.getIsbn(), b.getTitle(), b.getAuthor(), b.getGenre(), b.getPublishedYear(),
                total, available, waiting, copyDtos);
    }

    private static String barcode(Book b, int seq) {
        return "PT-%04d-%02d".formatted(b.getId(), seq);
    }

    private static String blankToNull(String s) { return s == null || s.isBlank() ? null : s.trim(); }
}
