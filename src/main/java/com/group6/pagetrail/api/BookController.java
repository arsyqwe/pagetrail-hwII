package com.group6.pagetrail.api;

import com.group6.pagetrail.api.dto.*;
import com.group6.pagetrail.service.BookService;
import com.group6.pagetrail.service.ReservationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;

@RestController
@RequestMapping("/api/v1/books")
@Tag(name = "Books", description = "Catalogue and physical copies")
public class BookController {

    private final BookService bookService;
    private final ReservationService reservationService;

    public BookController(BookService bookService, ReservationService reservationService) {
        this.bookService = bookService;
        this.reservationService = reservationService;
    }

    @GetMapping
    @Operation(summary = "Search books by title, author or ISBN")
    public Page<BookDto> search(@RequestParam(required = false) String q,
                                @RequestParam(required = false) String genre,
                                @RequestParam(defaultValue = "0") @Min(0) int page,
                                @RequestParam(defaultValue = "50") @Min(1) @Max(100) int size) {
        return bookService.search(q, genre, page, size);
    }

    @GetMapping("/genres")
    public List<String> genres() { return bookService.genres(); }

    @GetMapping("/{id}")
    public BookDto get(@PathVariable Long id) { return bookService.get(id); }

    @PostMapping
    @Operation(summary = "Catalogue a new book with N initial copies")
    public ResponseEntity<BookDto> create(@Valid @RequestBody BookRequest request) {
        BookDto created = bookService.create(request);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(created.id()).toUri()).body(created);
    }

    @PutMapping("/{id}")
    public BookDto update(@PathVariable Long id, @Valid @RequestBody BookRequest request) {
        return bookService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) { bookService.delete(id); }

    @PostMapping("/{id}/copies")
    @Operation(summary = "Add physical copies (they are handed to the waitlist first, asynchronously)")
    public BookDto addCopies(@PathVariable Long id, @Valid @RequestBody AddCopiesRequest request) {
        return bookService.addCopies(id, request.count());
    }

    @GetMapping("/{id}/waitlist")
    public List<ReservationDto> waitlist(@PathVariable Long id) { return reservationService.waitlist(id); }
}
