package library;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

public final class LibrarySystemTest {
    private static final String DUNE = "9780441172719";
    private static final String MESSIAH = "9780441172696";
    private static final String MARS = "9780553418026";
    private static final String PRIDE = "9780141439518";

    private final Catalog catalog = new Catalog();
    private final Inventory inventory = new Inventory();
    private final PatronRegistry patrons = new PatronRegistry();
    private final Instant now = Instant.parse("2025-05-01T12:00:00Z");
    private final Circulation circulation =
            new Circulation(catalog, inventory, patrons, Clock.fixed(now, ZoneOffset.UTC));
    private final NotificationInbox inbox = new NotificationInbox();

    private LibrarySystemTest() {
        circulation.subscribe(inbox);
        inventory.addBranch(new Branch("MAIN", "Main Branch"));
        inventory.addBranch(new Branch("WEST", "West Branch"));
        patrons.add(new Patron("P1", "Alex", "alex@example.test", Set.of("Science Fiction")));
        patrons.add(new Patron("P2", "Sam", "sam@example.test", Set.of("Fiction")));
        patrons.add(new Patron("P3", "Lee", "lee@example.test", Set.of()));
        catalog.add(new Book(DUNE, "Dune", "Frank Herbert", 1965, "Science Fiction"));
        circulation.addCopy(new BookCopy("C1", DUNE, "MAIN"));
    }

    public static void main(String[] args) {
        new LibrarySystemTest().catalogAndPatrons();
        new LibrarySystemTest().loansAndInventory();
        new LibrarySystemTest().reservationsAndNotifications();
        new LibrarySystemTest().incomingCopiesAndQueuedCancellation();
        new LibrarySystemTest().recommendations();
        System.out.println("Passed 5 integration scenarios.");
    }

    private void catalogAndPatrons() {
        equal(DUNE, catalog.search(Catalog.SearchField.ISBN, "978-0-441-17271-9").get(0).isbn());
        equal(1, catalog.search(Catalog.SearchField.TITLE, "DuN").size());
        equal(1, catalog.search(Catalog.SearchField.AUTHOR, "herbert").size());
        equal(0, catalog.search(Catalog.SearchField.TITLE, "unknown").size());
        rejects(() -> catalog.add(catalog.require(DUNE)), IllegalArgumentException.class);
        rejects(() -> circulation.addCopy(new BookCopy("C1", DUNE, "WEST")), IllegalArgumentException.class);
        rejects(() -> circulation.addCopy(new BookCopy("C2", MARS, "WEST")), IllegalArgumentException.class);
        rejects(() -> circulation.addCopy(new BookCopy("C2", DUNE, "INVALID")), IllegalArgumentException.class);
        catalog.update(new Book(DUNE, "Dune: Updated", "Frank Herbert", 1965, "Science Fiction"));
        equal("Dune: Updated", circulation.inventory("MAIN", null).get(0).book().title());
        rejects(() -> patrons.add(patrons.require("P1")), IllegalArgumentException.class);
        rejects(() -> patrons.update(new Patron("P4", "Unknown", "unknown@example.test", Set.of())),
                IllegalArgumentException.class);
        patrons.update(new Patron("P1", "Alex Rivera", "alex.r@example.test", Set.of("Fiction")));
        equal("Alex Rivera", patrons.require("P1").name());
        equal(Set.of("fiction"), patrons.require("P1").preferredGenres());
        rejects(() -> circulation.removeBook(DUNE), IllegalStateException.class);
        circulation.removeCopy("C1");
        circulation.removeBook(DUNE);
        equal(List.of(), catalog.search(Catalog.SearchField.ISBN, DUNE));
    }

    private void loansAndInventory() {
        Loan first = circulation.checkout("C1", "P1");
        equal(now, first.checkedOutAt());
        equal(List.of(first), circulation.history("P1"));
        equal(1, circulation.inventory("MAIN", Circulation.Status.BORROWED).size());
        rejects(() -> circulation.checkout("C1", "P2"), IllegalStateException.class);
        rejects(() -> circulation.transfer("C1", "WEST"), IllegalStateException.class);
        rejects(() -> circulation.removeCopy("C1"), IllegalStateException.class);
        catalog.update(new Book(DUNE, "Dune: Updated", "Frank Herbert", 1965, "Science Fiction"));
        patrons.update(new Patron("P1", "Alex Rivera", "alex.r@example.test", Set.of()));
        Loan closed = circulation.returnCopy("C1");
        equal(now, closed.returnedAt().orElseThrow());
        equal("Dune", closed.book().title());
        equal(List.of(closed), circulation.history("P1"));
        rejects(() -> circulation.returnCopy("C1"), IllegalStateException.class);
        circulation.transfer("C1", "WEST");
        equal(0, circulation.inventory("MAIN", null).size());
        equal(1, circulation.inventory("WEST", Circulation.Status.AVAILABLE).size());
        equal("MAIN", circulation.history("P1").get(0).copy().branchId());
        circulation.checkout("C1", "P1");
        equal(2, circulation.history("P1").size());
        equal("WEST", circulation.history("P1").get(1).copy().branchId());
    }

    private void reservationsAndNotifications() {
        rejects(() -> circulation.reserve(DUNE, "MAIN", "P2"), IllegalStateException.class);
        circulation.checkout("C1", "P1");
        rejects(() -> circulation.reserve(DUNE, "WEST", "P2"), IllegalStateException.class);
        rejects(() -> circulation.reserve(DUNE, "MAIN", "P1"), IllegalStateException.class);
        circulation.reserve(DUNE, "MAIN", "P2");
        rejects(() -> circulation.reserve(DUNE, "MAIN", "P2"), IllegalStateException.class);
        circulation.reserve(DUNE, "MAIN", "P3");
        circulation.returnCopy("C1");
        equal(1, circulation.inventory("MAIN", Circulation.Status.ON_HOLD).size());
        equal("C1", inbox.messages("P2").get(0).copy().id());
        equal(0, inbox.messages("P3").size());
        rejects(() -> circulation.checkout("C1", "P3"), IllegalStateException.class);
        rejects(() -> circulation.transfer("C1", "WEST"), IllegalStateException.class);
        circulation.cancelReservation(DUNE, "MAIN", "P2");
        equal(1, inbox.messages("P3").size());
        circulation.checkout("C1", "P3");
        circulation.returnCopy("C1");
        equal(1, circulation.inventory("MAIN", Circulation.Status.AVAILABLE).size());
        equal(1, inbox.messages("P3").size());
    }

    private void incomingCopiesAndQueuedCancellation() {
        circulation.checkout("C1", "P1");
        circulation.reserve(DUNE, "MAIN", "P2");
        circulation.reserve(DUNE, "MAIN", "P3");
        circulation.cancelReservation(DUNE, "MAIN", "P2");
        circulation.addCopy(new BookCopy("C2", DUNE, "WEST"));
        equal(0, inbox.messages("P3").size());
        circulation.transfer("C2", "MAIN");
        equal("C2", inbox.messages("P3").get(0).copy().id());
        circulation.reserve(DUNE, "MAIN", "P2");
        circulation.subscribe(event -> { throw new IllegalStateException("Deliberate observer failure"); });
        NotificationInbox secondObserver = new NotificationInbox();
        circulation.subscribe(secondObserver);
        circulation.addCopy(new BookCopy("C3", DUNE, "MAIN"));
        equal("C3", inbox.messages("P2").get(0).copy().id());
        equal(1, secondObserver.messages("P2").size());
        equal(2, circulation.inventory("MAIN", Circulation.Status.ON_HOLD).size());
        equal(1, circulation.inventory("MAIN", Circulation.Status.BORROWED).size());
    }

    private void recommendations() {
        catalog.add(new Book(MESSIAH, "Dune Messiah", "Frank Herbert", 1969, "Science Fiction"));
        catalog.add(new Book(MARS, "The Martian", "Andy Weir", 2014, "Science Fiction"));
        catalog.add(new Book(PRIDE, "Pride and Prejudice", "Jane Austen", 1813, "Fiction"));
        circulation.addCopy(new BookCopy("C2", MESSIAH, "WEST"));
        circulation.addCopy(new BookCopy("C3", MARS, "MAIN"));
        circulation.addCopy(new BookCopy("C4", PRIDE, "WEST"));
        circulation.addCopy(new BookCopy("C5", MESSIAH, "MAIN"));
        circulation.checkout("C1", "P1");
        circulation.returnCopy("C1");

        RecommendationService personalized =
                new RecommendationService(patrons, circulation, new PersonalizedRecommendations());
        RecommendationService newest =
                new RecommendationService(patrons, circulation, new NewestRecommendations());
        equal(List.of(MESSIAH, MARS, PRIDE), isbns(personalized.recommend("P1", 10)));
        equal(List.of(MESSIAH), isbns(personalized.recommend("P1", 1)));
        equal(List.of(PRIDE), isbns(personalized.recommend("P2", 1)));
        equal(List.of(MARS, MESSIAH), isbns(newest.recommend("P1", 2)));
        circulation.checkout("C3", "P2");
        equal(List.of(MESSIAH, PRIDE), isbns(newest.recommend("P1", 10)));
        rejects(() -> newest.recommend("P1", 0), IllegalArgumentException.class);
    }

    private static List<String> isbns(List<Book> books) {
        return books.stream().map(Book::isbn).toList();
    }

    private static void equal(Object expected, Object actual) {
        if (!expected.equals(actual)) {
            throw new AssertionError("Expected " + expected + ", got " + actual);
        }
    }

    private static void rejects(Runnable operation, Class<? extends RuntimeException> expected) {
        try {
            operation.run();
        } catch (RuntimeException failure) {
            if (expected.isInstance(failure)) {
                return;
            }
            throw new AssertionError("Expected " + expected.getSimpleName(), failure);
        }
        throw new AssertionError("Expected " + expected.getSimpleName());
    }
}
