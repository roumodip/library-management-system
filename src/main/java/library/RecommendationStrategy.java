package library;

import java.util.List;

public interface RecommendationStrategy {
    List<Book> recommend(Patron patron, List<Loan> history, List<Book> candidates, int limit);
}
