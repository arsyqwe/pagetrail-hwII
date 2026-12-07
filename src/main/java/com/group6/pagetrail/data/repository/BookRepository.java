package com.group6.pagetrail.data.repository;

import com.group6.pagetrail.data.entity.Book;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Locale;

public interface BookRepository extends JpaRepository<Book, Long> {

    boolean existsByIsbn(String isbn);

    /**
     * Case-insensitive search in title, author and ISBN, optionally limited to one genre.
     * A missing search text becomes the pattern "%" (matches everything), so the query never receives a
     * NULL parameter: PostgreSQL cannot always infer the type of a NULL parameter.
     */
    default Page<Book> search(String text, String genre, Pageable pageable) {
        String pattern = text == null ? "%" : "%" + text.toLowerCase(Locale.ROOT) + "%";
        return genre == null ? searchAllGenres(pattern, pageable) : searchInGenre(pattern, genre, pageable);
    }

    @Query("""
            select b from Book b
            where lower(b.title) like :pattern or lower(b.author) like :pattern or b.isbn like :pattern
            """)
    Page<Book> searchAllGenres(@Param("pattern") String pattern, Pageable pageable);

    @Query("""
            select b from Book b
            where lower(b.genre) = lower(:genre)
              and (lower(b.title) like :pattern or lower(b.author) like :pattern or b.isbn like :pattern)
            """)
    Page<Book> searchInGenre(@Param("pattern") String pattern, @Param("genre") String genre, Pageable pageable);

    @Query("select distinct b.genre from Book b where b.genre is not null order by b.genre")
    List<String> findGenres();
}
