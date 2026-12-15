package library;

import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Logger;

public final class Circulation {
    public enum Status { AVAILABLE, BORROWED, ON_HOLD }

    public record InventoryItem(BookCopy copy, Book book, Status status) {}

    private record ActiveLoan(String patronId, int historyIndex) {}

    private static final Logger LOG = Logger.getLogger(Circulation.class.getName());
    private final Catalog catalog;
    private final Inventory inventory;
    private final PatronRegistry patrons;
    private final Clock clock;
    private final Reservations reservations = new Reservations();
    private final Map<String, ActiveLoan> activeLoans = new HashMap<>();
    private final Map<String, List<Loan>> histories = new HashMap<>();

    public Circulation(Catalog catalog, Inventory inventory, PatronRegistry patrons, Clock clock) {
        this.catalog = Objects.requireNonNull(catalog);
        this.inventory = Objects.requireNonNull(inventory);
        this.patrons = Objects.requireNonNull(patrons);
        this.clock = Objects.requireNonNull(clock);
    }

    public void subscribe(HoldObserver observer) {
        reservations.subscribe(observer);
    }

    public void addCopy(BookCopy copy) {
        Book book = catalog.require(copy.isbn());
        inventory.add(copy);
        reservations.offer(copy, book, clock.instant());
    }

    public void removeCopy(String copyId) {
        BookCopy copy = inventory.requireCopy(copyId);
        requireAvailable(copy);
        inventory.remove(copy);
    }

    public void removeBook(String isbn) {
        Book book = catalog.require(isbn);
        if (inventory.copies().stream().anyMatch(copy -> copy.isbn().equals(book.isbn()))) {
            throw new IllegalStateException("Remove all physical copies before removing the title.");
        }
        catalog.remove(book.isbn());
    }

    public void transfer(String copyId, String destinationBranch) {
        BookCopy copy = inventory.requireCopy(copyId);
        requireAvailable(copy);
        BookCopy moved = inventory.transfer(copy, destinationBranch);
        reservations.offer(moved, catalog.require(moved.isbn()), clock.instant());
    }

    public Loan checkout(String copyId, String patronId) {
        BookCopy copy = inventory.requireCopy(copyId);
        Patron patron = patrons.require(patronId);
        if (status(copy) == Status.BORROWED) {
            throw new IllegalStateException("Copy is already borrowed.");
        }
        String holder = reservations.holder(copy);
        if (holder != null && !holder.equals(patron.id())) {
            throw new IllegalStateException("Copy is on hold for another patron.");
        }
        Loan loan = new Loan(copy, catalog.require(copy.isbn()), patron.id(), clock.instant(),
                Optional.empty());
        List<Loan> history = histories.computeIfAbsent(patron.id(), id -> new ArrayList<>());
        activeLoans.put(copy.id(), new ActiveLoan(patron.id(), history.size()));
        history.add(loan);
        reservations.release(copy);
        // A patron who gets an available copy no longer needs a place in the queue.
        reservations.cancelWaiting(copy.isbn(), copy.branchId(), patron.id());
        LOG.info(() -> "Checked out copy " + copy.id() + " to patron " + patron.id());
        return loan;
    }

    public Loan returnCopy(String copyId) {
        BookCopy copy = inventory.requireCopy(copyId);
        ActiveLoan active = activeLoans.get(copy.id());
        if (active == null) {
            throw new IllegalStateException("Copy has no active loan.");
        }
        List<Loan> history = histories.get(active.patronId());
        Loan closed = history.get(active.historyIndex()).close(clock.instant());
        history.set(active.historyIndex(), closed);
        activeLoans.remove(copy.id());
        LOG.info(() -> "Returned copy " + copy.id() + " to branch " + copy.branchId());
        reservations.offer(copy, catalog.require(copy.isbn()), closed.returnedAt().orElseThrow());
        return closed;
    }

    public void reserve(String isbn, String branchId, String patronId) {
        Book book = catalog.require(isbn);
        Branch branch = inventory.requireBranch(branchId);
        Patron patron = patrons.require(patronId);
        List<BookCopy> copies = matchingCopies(book.isbn(), branch.id());
        if (copies.stream().anyMatch(copy -> patron.id().equals(reservations.holder(copy)))) {
            throw new IllegalStateException("Patron already has a copy on hold here.");
        }
        if (copies.stream().map(copy -> activeLoans.get(copy.id())).filter(Objects::nonNull)
                .anyMatch(loan -> patron.id().equals(loan.patronId()))) {
            throw new IllegalStateException("Patron already has this book checked out at this branch.");
        }
        if (copies.stream().anyMatch(copy -> status(copy) == Status.AVAILABLE)) {
            throw new IllegalStateException("A copy is available at this branch.");
        }
        if (copies.stream().noneMatch(copy -> status(copy) == Status.BORROWED)) {
            throw new IllegalStateException("Reservations require a borrowed copy at this branch.");
        }
        reservations.enqueue(book.isbn(), branch.id(), patron.id());
    }

    public void cancelReservation(String isbn, String branchId, String patronId) {
        Book book = catalog.require(isbn);
        Branch branch = inventory.requireBranch(branchId);
        Patron patron = patrons.require(patronId);
        if (reservations.cancelWaiting(book.isbn(), branch.id(), patron.id())) {
            LOG.info(() -> "Canceled a waiting reservation for ISBN " + book.isbn());
            return;
        }
        BookCopy held = matchingCopies(book.isbn(), branch.id()).stream()
                .filter(copy -> patron.id().equals(reservations.holder(copy)))
                .findFirst().orElseThrow(() -> new IllegalStateException("Patron has no reservation here."));
        reservations.release(held);
        LOG.info(() -> "Canceled the hold on copy " + held.id());
        reservations.offer(held, book, clock.instant());
    }

    public List<Loan> history(String patronId) {
        Patron patron = patrons.require(patronId);
        return List.copyOf(histories.getOrDefault(patron.id(), List.of()));
    }

    /** A blank branch selects the entire network. A null status selects every status. */
    public List<InventoryItem> inventory(String branchId, Status filter) {
        String branch = branchId == null || branchId.isBlank()
                ? null : inventory.requireBranch(branchId).id();
        return inventory.copies().stream()
                .filter(copy -> branch == null || branch.equals(copy.branchId()))
                .map(copy -> new InventoryItem(copy, catalog.require(copy.isbn()), status(copy)))
                .filter(item -> filter == null || item.status() == filter)
                .toList();
    }

    private List<BookCopy> matchingCopies(String isbn, String branchId) {
        return inventory.copies().stream()
                .filter(copy -> copy.isbn().equals(isbn) && copy.branchId().equals(branchId))
                .toList();
    }

    private Status status(BookCopy copy) {
        if (activeLoans.containsKey(copy.id())) {
            return Status.BORROWED;
        }
        return reservations.holder(copy) == null ? Status.AVAILABLE : Status.ON_HOLD;
    }

    private void requireAvailable(BookCopy copy) {
        if (status(copy) != Status.AVAILABLE) {
            throw new IllegalStateException("Only available copies can be removed or transferred.");
        }
    }
}
