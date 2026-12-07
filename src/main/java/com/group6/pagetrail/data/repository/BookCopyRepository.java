package com.group6.pagetrail.data.repository;

import com.group6.pagetrail.data.entity.BookCopy;
import com.group6.pagetrail.data.entity.CopyStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BookCopyRepository extends JpaRepository<BookCopy, Long> {

    /** One row of {@link #countByStatusForBook}: a status and how many copies of the book have it. */
    interface StatusCount {
        CopyStatus getStatus();
        Long getTotal();
    }

    /** e.g. [AVAILABLE: 2, ON_LOAN: 1] for one book, computed by the database with GROUP BY. */
    @Query("""
            select c.status as status, count(c) as total
            from BookCopy c
            where c.book.id = :bookId
            group by c.status
            """)
    List<StatusCount> countByStatusForBook(@Param("bookId") Long bookId);

    /** The least-used copy on the shelf, so wear is spread evenly across copies. */
    Optional<BookCopy> findFirstByBookIdAndStatusOrderByTimesBorrowedAscIdAsc(Long bookId, CopyStatus status);

    long countByBookIdAndStatus(Long bookId, CopyStatus status);

    long countByStatus(CopyStatus status);
}
