package library;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public final class RecommendationService {
    private final PatronRegistry patrons;
    private final Circulation circulation;
    private final RecommendationStrategy strategy;

    public RecommendationService(PatronRegistry patrons, Circulation circulation,
                                 RecommendationStrategy strategy) {
        this.patrons = Objects.requireNonNull(patrons);
        this.circulation = Objects.requireNonNull(circulation);
        this.strategy = Objects.requireNonNull(strategy);
    }

    public List<Book> recommend(String patronId, int limit) {
        if (limit < 1) {
            throw new IllegalArgumentException("Recommendation limit must be positive.");
        }
        Patron patron = patrons.require(patronId);
        List<Loan> history = circulation.history(patron.id());
        Set<String> read = new HashSet<>();
        for (Loan loan : history) {
            read.add(loan.book().isbn());
        }
        Map<String, Book> candidates = new LinkedHashMap<>();
        for (Circulation.InventoryItem item : circulation.inventory(null, Circulation.Status.AVAILABLE)) {
            if (!read.contains(item.book().isbn())) {
                candidates.putIfAbsent(item.book().isbn(), item.book());
            }
        }
        return strategy.recommend(patron, history, List.copyOf(candidates.values()), limit);
    }
}
