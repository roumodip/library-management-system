package library;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

public final class Catalog {
    public enum SearchField { TITLE, AUTHOR, ISBN }

    private static final Logger LOG = Logger.getLogger(Catalog.class.getName());
    private final Map<String, Book> books = new LinkedHashMap<>();

    public void add(Book book) {
        if (books.putIfAbsent(book.isbn(), book) != null) {
            throw new IllegalArgumentException("ISBN already cataloged: " + book.isbn());
        }
        LOG.info(() -> "Cataloged ISBN " + book.isbn());
    }

    public void update(Book book) {
        require(book.isbn());
        books.put(book.isbn(), book);
        LOG.info(() -> "Updated ISBN " + book.isbn());
    }

    void remove(String isbn) {
        books.remove(require(isbn).isbn());
        LOG.info(() -> "Removed ISBN " + isbn);
    }

    public Book require(String isbn) {
        Book book = books.get(Checks.isbn(isbn));
        if (book == null) {
            throw new IllegalArgumentException("Unknown ISBN: " + isbn);
        }
        return book;
    }

    public List<Book> list() {
        return List.copyOf(books.values());
    }

    public List<Book> search(SearchField field, String query) {
        String term = Checks.key(Checks.text(query, "Search query"));
        if (field == SearchField.ISBN) {
            Book book = books.get(Checks.isbn(term));
            return book == null ? List.of() : List.of(book);
        }
        return books.values().stream()
                .filter(book -> Checks.key(field == SearchField.TITLE ? book.title() : book.author())
                        .contains(term))
                .sorted(Comparator.comparing(Book::title, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(Book::isbn))
                .toList();
    }
}
