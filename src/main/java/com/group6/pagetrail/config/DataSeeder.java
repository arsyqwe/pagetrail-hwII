package com.group6.pagetrail.config;

import com.group6.pagetrail.data.entity.Book;
import com.group6.pagetrail.data.entity.Member;
import com.group6.pagetrail.data.repository.BookRepository;
import com.group6.pagetrail.data.repository.MemberRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fills an empty database with sample members and books when the application starts
 * (only if pagetrail.seed-data=true). It does nothing if the database already has data.
 * The order matters for the demo in the README: member #1 is Ayşe Yılmaz and book #2 is
 * "Tutunamayanlar" with a single copy (PT-0002-01).
 */
@Component
@ConditionalOnProperty(prefix = "pagetrail", name = "seed-data", havingValue = "true")
public class DataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final BookRepository books;
    private final MemberRepository members;

    public DataSeeder(BookRepository books, MemberRepository members) {
        this.books = books;
        this.members = members;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (books.count() > 0 || members.count() > 0) {
            log.info("Seed data skipped: the database already contains data");
            return;
        }

        // Trust score decides the tier: GOLD >= 80 (5 books), SILVER >= 40 (3 books), BRONZE below 40 (1 book).
        // Mehmet starts at 45: one overdue loan (-10) drops him to BRONZE, which shows a tier change in the demo.
        members.save(new Member("Ayşe Yılmaz", "ayse.yilmaz@example.com", 85));
        members.save(new Member("Mehmet Demir", "mehmet.demir@example.com", 45));
        members.save(new Member("Zeynep Kaya", "zeynep.kaya@example.com", 65));
        members.save(new Member("Can Öztürk", "can.ozturk@example.com", 35));
        members.save(new Member("Elif Şahin", "elif.sahin@example.com", 95));

        // ISBNs of the Turkish titles are sample values for the demo.
        book("9786050000011", "Saatleri Ayarlama Enstitüsü", "Ahmet Hamdi Tanpınar", "Novel", 1961, 2);
        book("9786050000028", "Tutunamayanlar", "Oğuz Atay", "Novel", 1972, 1);
        book("9786050000035", "İnce Memed", "Yaşar Kemal", "Novel", 1955, 3);
        book("9786050000042", "Kürk Mantolu Madonna", "Sabahattin Ali", "Novel", 1943, 2);
        book("9786050000059", "Benim Adım Kırmızı", "Orhan Pamuk", "Novel", 1998, 2);
        book("9780132350884", "Clean Code", "Robert C. Martin", "Software", 2008, 2);
        book("9780136886099", "Software Architecture in Practice", "Len Bass, Paul Clements, Rick Kazman", "Software", 2021, 2);
        book("9780201633610", "Design Patterns", "Erich Gamma, Richard Helm, Ralph Johnson, John Vlissides", "Software", 1994, 1);
        book("9780451524935", "1984", "George Orwell", "Dystopia", 1949, 2);
        book("9780062316097", "Sapiens", "Yuval Noah Harari", "History", 2011, 1);

        log.info("Seed data inserted: {} members, {} books", members.count(), books.count());
    }

    private void book(String isbn, String title, String author, String genre, int year, int copies) {
        Book book = books.save(new Book(isbn, title, author, genre, year)); // INSERT now → the id is known
        for (int i = 1; i <= copies; i++) {
            // Same barcode format as BookService: PT-<book id>-<copy number>
            book.addCopy("PT-%04d-%02d".formatted(book.getId(), i));
        }
        // The copies are inserted at commit, through CascadeType.ALL on Book.copies.
    }
}
