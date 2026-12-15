package library;

import java.util.Comparator;
import java.util.List;

public final class NewestRecommendations implements RecommendationStrategy {
    @Override
    public List<Book> recommend(Patron patron, List<Loan> history, List<Book> candidates, int limit) {
        return candidates.stream()
                .sorted(Comparator.comparingInt(Book::publicationYear).reversed()
                        .thenComparing(Book::title, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(Book::isbn))
                .limit(limit)
                .toList();
    }
}
