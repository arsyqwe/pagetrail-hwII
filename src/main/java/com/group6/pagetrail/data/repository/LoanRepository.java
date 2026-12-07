package com.group6.pagetrail.data.repository;

import com.group6.pagetrail.data.entity.Loan;
import com.group6.pagetrail.data.entity.LoanStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    List<Loan> findTop50ByOrderByLoanedAtDesc();

    List<Loan> findByStatusInOrderByDueAtAsc(Collection<LoanStatus> statuses);

    List<Loan> findByMemberIdOrderByLoanedAtDesc(Long memberId);

    /** Lending history of one physical copy (used by the Book Passport). */
    List<Loan> findByCopyIdOrderByLoanedAtAsc(Long copyId);

    boolean existsByMemberIdAndStatus(Long memberId, LoanStatus status);

    long countByMemberIdAndStatusIn(Long memberId, Collection<LoanStatus> statuses);

    long countByStatus(LoanStatus status);

    /** True if any copy of the book was ever lent (such a book cannot be deleted). */
    boolean existsByCopyBookId(Long bookId);

    /** Does the member currently have any copy of this book? Joins loan → copy → book. */
    @Query("""
            select case when count(l) > 0 then true else false end
            from Loan l
            where l.member.id = :memberId
              and l.copy.book.id = :bookId
              and l.status in :statuses
            """)
    boolean memberHoldsBook(@Param("memberId") Long memberId, @Param("bookId") Long bookId,
                            @Param("statuses") Collection<LoanStatus> statuses);
}
