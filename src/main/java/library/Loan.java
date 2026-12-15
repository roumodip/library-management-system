package library;

import java.time.Instant;
import java.util.Optional;

public record Loan(BookCopy copy, Book book, String patronId, Instant checkedOutAt,
                   Optional<Instant> returnedAt) {
    Loan close(Instant time) {
        return new Loan(copy, book, patronId, checkedOutAt, Optional.of(time));
    }
}
