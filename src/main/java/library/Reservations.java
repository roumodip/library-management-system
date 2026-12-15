package library;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

final class Reservations {
    private record Location(String isbn, String branchId) {
        static Location of(BookCopy copy) {
            return new Location(copy.isbn(), copy.branchId());
        }
    }

    private static final Logger LOG = Logger.getLogger(Reservations.class.getName());
    private final Map<Location, Deque<String>> waiting = new HashMap<>();
    private final Map<String, String> heldByCopy = new HashMap<>();
    private final List<HoldObserver> observers = new ArrayList<>();

    void subscribe(HoldObserver observer) {
        Objects.requireNonNull(observer, "Observer");
        if (!observers.contains(observer)) {
            observers.add(observer);
        }
    }

    String holder(BookCopy copy) {
        return heldByCopy.get(copy.id());
    }

    void release(BookCopy copy) {
        heldByCopy.remove(copy.id());
    }

    void enqueue(String isbn, String branchId, String patronId) {
        Deque<String> queue = waiting.computeIfAbsent(new Location(isbn, branchId),
                location -> new ArrayDeque<>());
        if (queue.contains(patronId)) {
            throw new IllegalStateException("Patron already has a reservation here.");
        }
        queue.addLast(patronId);
        LOG.info(() -> "Queued reservation for ISBN " + isbn + " at " + branchId);
    }

    boolean cancelWaiting(String isbn, String branchId, String patronId) {
        Location location = new Location(isbn, branchId);
        Deque<String> queue = waiting.get(location);
        if (queue == null || !queue.remove(patronId)) {
            return false;
        }
        if (queue.isEmpty()) {
            waiting.remove(location);
        }
        return true;
    }

    void offer(BookCopy copy, Book book, Instant time) {
        Location location = Location.of(copy);
        Deque<String> queue = waiting.get(location);
        if (queue == null) {
            return;
        }
        String patronId = queue.removeFirst();
        if (queue.isEmpty()) {
            waiting.remove(location);
        }
        heldByCopy.put(copy.id(), patronId);
        HoldReady event = new HoldReady(patronId, copy, book, time);
        for (HoldObserver observer : List.copyOf(observers)) {
            try {
                observer.onHoldReady(event);
            } catch (RuntimeException failure) {
                LOG.log(Level.WARNING, "Hold notification observer failed for copy " + copy.id(), failure);
            }
        }
    }
}
