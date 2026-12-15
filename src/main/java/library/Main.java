package library;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.logging.LogManager;
import java.util.logging.Logger;
import java.util.stream.Collectors;

public final class Main {
    private static final Logger LOG = Logger.getLogger(Main.class.getName());
    private final Catalog catalog = new Catalog();
    private final Inventory inventory = new Inventory();
    private final PatronRegistry patrons = new PatronRegistry();
    private final Circulation circulation = new Circulation(catalog, inventory, patrons, Clock.systemUTC());
    private final NotificationInbox inbox = new NotificationInbox();
    private final RecommendationService personalized =
            new RecommendationService(patrons, circulation, new PersonalizedRecommendations());
    private final RecommendationService newest =
            new RecommendationService(patrons, circulation, new NewestRecommendations());

    private Main() {
        circulation.subscribe(inbox);
    }

    public static void main(String[] args) throws IOException {
        if (System.getProperty("java.util.logging.config.file") == null
                && System.getProperty("java.util.logging.config.class") == null) {
            try (var configuration = Main.class.getResourceAsStream("/logging.properties")) {
                if (configuration != null) {
                    LogManager.getLogManager().readConfiguration(configuration);
                }
            }
        }
        if (args.length > 1 || (args.length == 1 && !args[0].equals("--empty"))) {
            System.err.println("Usage: java -jar LibraryManagementSystem.jar [--empty]");
            System.exit(2);
        }
        Main app = new Main();
        if (args.length == 0) {
            app.loadDemoData();
            System.out.println("Library Management System. Sample data loaded. Type help for commands.");
        } else {
            System.out.println("Library Management System. Empty library. Type help for commands.");
        }
        app.run();
    }

    private void run() throws IOException {
        BufferedReader input = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        while (true) {
            System.out.print("library> ");
            System.out.flush();
            String line = input.readLine();
            if (line == null) {
                break;
            }
            String[] parts = line.strip().split("\\s+", 2);
            String command = parts[0].toLowerCase(Locale.ROOT);
            if (command.equals("exit") || command.equals("quit")) {
                break;
            }
            String[] fields = parts.length == 1 ? new String[0]
                    : Arrays.stream(parts[1].split("\\|", -1)).map(String::strip).toArray(String[]::new);
            try {
                execute(command, fields);
            } catch (IllegalArgumentException | IllegalStateException error) {
                System.out.println("Error: " + error.getMessage());
                LOG.warning(() -> "Rejected command " + command + ": " + error.getMessage());
            }
        }
        System.out.println("Goodbye.");
    }

    private void execute(String command, String[] fields) {
        int arity = switch (command) {
            case "", "help", "branches", "books", "patrons" -> 0;
            case "remove-book", "remove-copy", "return", "history", "notifications" -> 1;
            case "add-branch", "search", "inventory", "transfer", "checkout" -> 2;
            case "add-copy", "reserve", "cancel-reservation", "recommend" -> 3;
            case "add-patron", "update-patron" -> 4;
            case "add-book", "update-book" -> 5;
            default -> throw new IllegalArgumentException("Unknown command. Type help for commands.");
        };
        if (fields.length != arity) {
            throw new IllegalArgumentException("Expected " + arity + " fields. Type help for syntax.");
        }
        switch (command) {
            case "" -> { }
            case "help" -> printHelp();
            case "branches" -> printRows(inventory.branches().stream()
                    .map(branch -> branch.id() + " | " + branch.name()).toList());
            case "books" -> printRows(catalog.list().stream().map(Main::describeBook).toList());
            case "patrons" -> printRows(patrons.list().stream().map(Person::description).toList());
            case "add-branch" -> {
                inventory.addBranch(new Branch(fields[0], fields[1]));
                System.out.println("Branch added.");
            }
            case "add-book", "update-book" -> {
                Book book = new Book(fields[0], fields[1], fields[2],
                        parseNumber(fields[3], "Publication year"), fields[4]);
                if (command.equals("add-book")) {
                    catalog.add(book);
                } else {
                    catalog.update(book);
                }
                System.out.println("Book saved.");
            }
            case "remove-book" -> {
                circulation.removeBook(fields[0]);
                System.out.println("Book removed.");
            }
            case "add-copy" -> {
                circulation.addCopy(new BookCopy(fields[0], fields[1], fields[2]));
                System.out.println("Copy added.");
            }
            case "remove-copy" -> {
                circulation.removeCopy(fields[0]);
                System.out.println("Copy removed.");
            }
            case "search" -> {
                Catalog.SearchField field = parseSearchField(fields[0]);
                printRows(catalog.search(field, fields[1]).stream().map(Main::describeBook).toList());
            }
            case "inventory" -> {
                String branch = fields[0].equals("*") ? null : fields[0];
                Circulation.Status status = fields[1].equals("*") ? null : parseStatus(fields[1]);
                printRows(circulation.inventory(branch, status).stream()
                        .map(item -> "%s | %s | %s | %s".formatted(item.copy().id(), item.copy().branchId(),
                                item.status(), describeBook(item.book()))).toList());
            }
            case "transfer" -> {
                circulation.transfer(fields[0], fields[1]);
                System.out.println("Copy transferred.");
            }
            case "add-patron", "update-patron" -> {
                Set<String> genres = Arrays.stream(fields[3].split(","))
                        .map(String::strip).filter(genre -> !genre.isEmpty()).collect(Collectors.toSet());
                Patron patron = new Patron(fields[0], fields[1], fields[2], genres);
                if (command.equals("add-patron")) {
                    patrons.add(patron);
                } else {
                    patrons.update(patron);
                }
                System.out.println("Patron saved.");
            }
            case "checkout" -> {
                circulation.checkout(fields[0], fields[1]);
                System.out.println("Copy checked out.");
            }
            case "return" -> {
                circulation.returnCopy(fields[0]);
                System.out.println("Copy returned.");
            }
            case "history" -> printRows(circulation.history(fields[0]).stream()
                    .map(loan -> "%s | %s | %s | checked out %s | %s".formatted(loan.copy().id(),
                            loan.copy().branchId(), loan.book().title(), loan.checkedOutAt(),
                            loan.returnedAt().map(time -> "returned " + time).orElse("still borrowed")))
                    .toList());
            case "reserve" -> {
                circulation.reserve(fields[0], fields[1], fields[2]);
                System.out.println("Reservation queued.");
            }
            case "cancel-reservation" -> {
                circulation.cancelReservation(fields[0], fields[1], fields[2]);
                System.out.println("Reservation canceled.");
            }
            case "notifications" -> printRows(inbox.messages(patrons.require(fields[0]).id()).stream()
                    .map(event -> "%s | %s is ready at %s (copy %s)".formatted(event.notifiedAt(),
                            event.book().title(), event.copy().branchId(), event.copy().id())).toList());
            case "recommend" -> {
                RecommendationService service = switch (Checks.key(fields[1])) {
                    case "personalized" -> personalized;
                    case "newest" -> newest;
                    default -> throw new IllegalArgumentException("Choose personalized or newest.");
                };
                printRows(service.recommend(fields[0], parseNumber(fields[2], "Limit")).stream()
                        .map(Main::describeBook).toList());
            }
        }
    }

    private static Catalog.SearchField parseSearchField(String value) {
        try {
            return Catalog.SearchField.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException error) {
            throw new IllegalArgumentException("Choose title, author, or isbn.");
        }
    }

    private static Circulation.Status parseStatus(String value) {
        try {
            return Circulation.Status.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException error) {
            throw new IllegalArgumentException("Choose available, borrowed, on_hold, or *.");
        }
    }

    private static int parseNumber(String value, String field) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException error) {
            throw new IllegalArgumentException(field + " must be a whole number.");
        }
    }

    private static void printRows(Iterable<String> rows) {
        if (!rows.iterator().hasNext()) {
            System.out.println("No results.");
            return;
        }
        rows.forEach(System.out::println);
    }

    private static String describeBook(Book book) {
        return "%s | %s | %s | %d | %s".formatted(book.isbn(), book.title(), book.author(),
                book.publicationYear(), book.genre());
    }

    private static void printHelp() {
        System.out.print("""
                Catalog
                  books
                  add-book ISBN | title | author | year | genre
                  update-book ISBN | title | author | year | genre
                  remove-book ISBN
                  search title/author/isbn | query

                Branches and inventory
                  branches
                  add-branch branch-id | name
                  add-copy copy-id | ISBN | branch-id
                  remove-copy copy-id
                  inventory branch-id/* | available/borrowed/on_hold/*
                  transfer copy-id | destination-branch-id

                Patrons and lending
                  patrons
                  add-patron patron-id | name | email | comma-separated genres (may be blank)
                  update-patron patron-id | name | email | comma-separated genres (may be blank)
                  checkout copy-id | patron-id
                  return copy-id
                  history patron-id

                Reservations and recommendations
                  reserve ISBN | branch-id | patron-id
                  cancel-reservation ISBN | branch-id | patron-id
                  notifications patron-id
                  recommend patron-id | personalized/newest | limit

                  help
                  exit
                """);
    }

    private void loadDemoData() {
        inventory.addBranch(new Branch("MAIN", "Main Library"));
        inventory.addBranch(new Branch("WEST", "West Library"));
        catalog.add(new Book("9780441172719", "Dune", "Frank Herbert", 1965, "Science Fiction"));
        catalog.add(new Book("9780593135204", "Project Hail Mary", "Andy Weir", 2021, "Science Fiction"));
        catalog.add(new Book("9780141439518", "Pride and Prejudice", "Jane Austen", 1813, "Fiction"));
        circulation.addCopy(new BookCopy("C1", "9780441172719", "MAIN"));
        circulation.addCopy(new BookCopy("C2", "9780441172719", "WEST"));
        circulation.addCopy(new BookCopy("C3", "9780593135204", "MAIN"));
        circulation.addCopy(new BookCopy("C4", "9780141439518", "WEST"));
        patrons.add(new Patron("P1", "Alex Rivera", "alex@example.test", Set.of("Science Fiction")));
        patrons.add(new Patron("P2", "Sam Chen", "sam@example.test", Set.of("Fiction")));
    }
}
