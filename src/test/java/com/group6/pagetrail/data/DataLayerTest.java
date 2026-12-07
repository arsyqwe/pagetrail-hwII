package com.group6.pagetrail.data;

import com.group6.pagetrail.data.entity.*;
import com.group6.pagetrail.data.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Data layer: entities, relations, custom queries and constraints (in-memory H2, PostgreSQL mode). */
@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class DataLayerTest {

    private static final EnumSet<LoanStatus> OPEN = EnumSet.of(LoanStatus.ACTIVE, LoanStatus.OVERDUE);

    @Autowired TestEntityManager em;
    @Autowired BookRepository books;
    @Autowired BookCopyRepository copies;
    @Autowired MemberRepository members;
    @Autowired LoanRepository loans;
    @Autowired ReservationRepository reservations;
    @Autowired NotificationRepository notifications;

    @Test
    void copiesAreSavedWithTheirBookAndCountedByStatus() {
        Book book = books.save(new Book("9780000000001", "Test Book", "Author", "Genre", 2000));
        book.addCopy("T-0001-01");
        book.addCopy("T-0001-02").setStatus(CopyStatus.ON_LOAN);
        book.addCopy("T-0001-03");
        em.flush();
        em.clear();

        Map<CopyStatus, Long> counts = copies.countByStatusForBook(book.getId()).stream()
                .collect(Collectors.toMap(BookCopyRepository.StatusCount::getStatus, BookCopyRepository.StatusCount::getTotal));
        assertThat(counts).containsEntry(CopyStatus.AVAILABLE, 2L).containsEntry(CopyStatus.ON_LOAN, 1L);
        assertThat(books.findById(book.getId()).orElseThrow().getCopies())
                .extracting(BookCopy::getBarcode).containsExactly("T-0001-01", "T-0001-02", "T-0001-03");
    }

    @Test
    void searchIsCaseInsensitiveAndCanFilterByGenre() {
        books.save(new Book("9780000000002", "Clean Code", "Robert C. Martin", "Software", 2008));
        books.save(new Book("9780000000003", "Design Patterns", "Erich Gamma", "Software", 1994));
        books.save(new Book("9780000000004", "1984", "George Orwell", "Dystopia", 1949));
        PageRequest page = PageRequest.of(0, 10, Sort.by("title"));

        assertThat(books.search("ORWELL", null, page).getContent()).extracting(Book::getTitle).containsExactly("1984");
        assertThat(books.search(null, "software", page).getContent()).extracting(Book::getTitle)
                .containsExactly("Clean Code", "Design Patterns");
        assertThat(books.search("clean", "Software", page).getTotalElements()).isEqualTo(1);
        assertThat(books.search("9780000000004", null, page).getTotalElements()).isEqualTo(1);
        assertThat(books.search(null, null, page).getTotalElements()).isEqualTo(3);
        assertThat(books.findGenres()).containsExactly("Dystopia", "Software");
    }

    @Test
    void theLeastUsedAvailableCopyIsChosen() {
        Book book = books.save(new Book("9780000000005", "Popular", "Author", null, null));
        BookCopy worn = book.addCopy("P-01");
        worn.incrementTimesBorrowed();
        worn.incrementTimesBorrowed();
        BookCopy fresh = book.addCopy("P-02");
        book.addCopy("P-03").setStatus(CopyStatus.ON_LOAN);
        em.flush();

        assertThat(copies.findFirstByBookIdAndStatusOrderByTimesBorrowedAscIdAsc(book.getId(), CopyStatus.AVAILABLE))
                .get().extracting(BookCopy::getBarcode).isEqualTo("P-02");
        assertThat(fresh.getTimesBorrowed()).isZero();
    }

    @Test
    void openLoansAreFoundThroughTheLoanCopyBookJoin() {
        Member ayse = members.save(new Member("Ayşe Yılmaz", "ayse@example.com"));
        Book book = books.save(new Book("9780000000006", "Tutunamayanlar", "Oğuz Atay", "Novel", 1972));
        BookCopy copy = book.addCopy("PT-01");
        em.flush();
        Instant now = Instant.now();
        Loan loan = loans.save(new Loan(copy, ayse, now, now.plus(14, ChronoUnit.DAYS)));

        assertThat(loans.memberHoldsBook(ayse.getId(), book.getId(), OPEN)).isTrue();
        assertThat(loans.countByMemberIdAndStatusIn(ayse.getId(), OPEN)).isEqualTo(1);
        assertThat(loans.existsByCopyBookId(book.getId())).isTrue();
        assertThat(loans.existsByMemberIdAndStatus(ayse.getId(), LoanStatus.OVERDUE)).isFalse();

        loan.setStatus(LoanStatus.OVERDUE);
        em.flush();
        assertThat(loans.existsByMemberIdAndStatus(ayse.getId(), LoanStatus.OVERDUE)).isTrue();

        loan.setStatus(LoanStatus.RETURNED);
        em.flush();
        assertThat(loans.memberHoldsBook(ayse.getId(), book.getId(), OPEN)).isFalse();
        assertThat(loans.findByCopyIdOrderByLoanedAtAsc(copy.getId())).hasSize(1);
    }

    @Test
    void waitlistIsFirstComeFirstServed() {
        Book book = books.save(new Book("9780000000007", "Waited", "Author", null, null));
        Member first = members.save(new Member("First Member", "first@example.com"));
        Member second = members.save(new Member("Second Member", "second@example.com"));
        reservations.save(new Reservation(book, first));
        reservations.save(new Reservation(book, second));

        assertThat(reservations.findFirstByBookIdAndStatusOrderByCreatedAtAscIdAsc(book.getId(), ReservationStatus.WAITING))
                .get().extracting(r -> r.getMember().getFullName()).isEqualTo("First Member");
        assertThat(reservations.countByBookIdAndStatus(book.getId(), ReservationStatus.WAITING)).isEqualTo(2);
    }

    @Test
    void duplicateIsbnIsRejectedByTheDatabase() {
        books.saveAndFlush(new Book("9780000000008", "Original", "Author", null, null));
        assertThatThrownBy(() -> books.saveAndFlush(new Book("9780000000008", "Copy", "Author", null, null)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void staleUpdateOfACopyFailsWithOptimisticLocking() {
        Book book = books.save(new Book("9780000000009", "Locked", "Author", null, null));
        book.addCopy("L-01");
        em.flush();
        Long copyId = book.getCopies().get(0).getId();
        em.clear();

        BookCopy stale = copies.findById(copyId).orElseThrow();   // version 0
        em.detach(stale);
        BookCopy current = copies.findById(copyId).orElseThrow();
        current.setStatus(CopyStatus.ON_LOAN);
        em.flush();                                                 // version 0 -> 1

        stale.setStatus(CopyStatus.SHELVING);                       // still thinks it is version 0
        assertThatThrownBy(() -> copies.saveAndFlush(stale)).isInstanceOf(OptimisticLockingFailureException.class);
    }

    @Test
    void notificationsAreNewestFirstWithUnreadCount() {
        Member m = members.save(new Member("Reader", "reader@example.com"));
        notifications.save(new Notification(m, "loan.created", "You borrowed a book", "event-1"));
        Notification read = notifications.save(new Notification(m, "loan.due-soon", "Your book is due soon", "event-2"));
        read.setReadFlag(true);
        em.flush();

        assertThat(notifications.findTop30ByMemberIdOrderByCreatedAtDesc(m.getId())).hasSize(2);
        assertThat(notifications.countByMemberIdAndReadFlagFalse(m.getId())).isEqualTo(1);
        assertThat(notifications.existsBySourceEventId("event-1")).isTrue();
        assertThat(notifications.existsBySourceEventId("event-3")).isFalse();
    }

    @Test
    void sameMessageCannotCreateTwoNotifications() {
        Member m = members.save(new Member("Reader Two", "reader2@example.com"));
        notifications.saveAndFlush(new Notification(m, "loan.created", "First", "event-dup"));
        assertThatThrownBy(() -> notifications.saveAndFlush(new Notification(m, "loan.created", "Again", "event-dup")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void trustScoreStaysBetween0And100AndDecidesTheTier() {
        Member m = new Member("New Member", "new@example.com");
        assertThat(m.getTrustScore()).isEqualTo(Member.INITIAL_TRUST);
        assertThat(m.getTier()).isEqualTo(Tier.SILVER);
        assertThat(m.getTier().loanLimit()).isEqualTo(3);

        m.setTrustScore(35);                                   // e.g. 45 - 10 after an overdue loan
        assertThat(m.getTier()).isEqualTo(Tier.BRONZE);
        assertThat(m.getTier().loanLimit()).isEqualTo(1);
        m.setTrustScore(500);
        assertThat(m.getTrustScore()).isEqualTo(100);
        assertThat(m.getTier()).isEqualTo(Tier.GOLD);
        m.setTrustScore(-500);
        assertThat(m.getTrustScore()).isZero();

        assertThat(Tier.fromScore(39)).isEqualTo(Tier.BRONZE);
        assertThat(Tier.fromScore(40)).isEqualTo(Tier.SILVER);
        assertThat(Tier.fromScore(79)).isEqualTo(Tier.SILVER);
        assertThat(Tier.fromScore(80)).isEqualTo(Tier.GOLD);
    }
}
