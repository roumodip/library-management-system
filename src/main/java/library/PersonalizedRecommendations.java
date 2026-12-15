package library;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

public final class PersonalizedRecommendations implements RecommendationStrategy {
    private record RankedBook(Book book, long score) {}

    private static final Comparator<RankedBook> BEST_FIRST =
            Comparator.comparingLong(RankedBook::score).reversed()
                    .thenComparing(item -> item.book().title(), String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(item -> item.book().isbn());

    @Override
    public List<Book> recommend(Patron patron, List<Loan> history, List<Book> candidates, int limit) {
        Map<String, Integer> genreCounts = new HashMap<>();
        Map<String, Integer> authorCounts = new HashMap<>();
        for (Loan loan : history) {
            genreCounts.merge(Checks.key(loan.book().genre()), 1, Integer::sum);
            authorCounts.merge(Checks.key(loan.book().author()), 1, Integer::sum);
        }
        PriorityQueue<RankedBook> best = new PriorityQueue<>(BEST_FIRST.reversed());
        for (Book book : candidates) {
            String genre = Checks.key(book.genre());
            long score = (patron.preferredGenres().contains(genre) ? 5L : 0L)
                    + 3L * genreCounts.getOrDefault(genre, 0)
                    + 2L * authorCounts.getOrDefault(Checks.key(book.author()), 0);
            RankedBook ranked = new RankedBook(book, score);
            if (best.size() < limit) {
                best.add(ranked);
            } else if (BEST_FIRST.compare(ranked, best.element()) < 0) {
                best.remove();
                best.add(ranked);
            }
        }
        return best.stream().sorted(BEST_FIRST).map(RankedBook::book).toList();
    }
}
