package library;

import java.util.Set;
import java.util.stream.Collectors;

public final class Patron extends Person {
    private final Set<String> preferredGenres;

    public Patron(String id, String name, String email, Set<String> preferredGenres) {
        super(id, name, email);
        this.preferredGenres = preferredGenres.stream()
                .map(genre -> Checks.key(Checks.text(genre, "Preferred genre")))
                .collect(Collectors.toUnmodifiableSet());
    }

    public Set<String> preferredGenres() { return preferredGenres; }

    @Override
    public String description() {
        return "%s | %s | %s | genres: %s".formatted(id(), name(), email(),
                preferredGenres.stream().sorted().toList());
    }
}
