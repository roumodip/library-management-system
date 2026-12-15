package library;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

public final class Inventory {
    private static final Logger LOG = Logger.getLogger(Inventory.class.getName());
    private final Map<String, Branch> branches = new LinkedHashMap<>();
    private final Map<String, BookCopy> copies = new LinkedHashMap<>();

    public void addBranch(Branch branch) {
        if (branches.putIfAbsent(branch.id(), branch) != null) {
            throw new IllegalArgumentException("Branch ID already exists: " + branch.id());
        }
        LOG.info(() -> "Opened branch " + branch.id());
    }

    public List<Branch> branches() {
        return List.copyOf(branches.values());
    }

    public Branch requireBranch(String id) {
        Branch branch = branches.get(Checks.text(id, "Branch ID"));
        if (branch == null) {
            throw new IllegalArgumentException("Unknown branch: " + id);
        }
        return branch;
    }

    BookCopy requireCopy(String id) {
        BookCopy copy = copies.get(Checks.text(id, "Copy ID"));
        if (copy == null) {
            throw new IllegalArgumentException("Unknown copy: " + id);
        }
        return copy;
    }

    List<BookCopy> copies() {
        return List.copyOf(copies.values());
    }

    void add(BookCopy copy) {
        requireBranch(copy.branchId());
        if (copies.putIfAbsent(copy.id(), copy) != null) {
            throw new IllegalArgumentException("Copy ID already exists: " + copy.id());
        }
        LOG.info(() -> "Added copy " + copy.id() + " at " + copy.branchId());
    }

    void remove(BookCopy copy) {
        copies.remove(copy.id());
        LOG.info(() -> "Removed copy " + copy.id());
    }

    BookCopy transfer(BookCopy copy, String destination) {
        Branch branch = requireBranch(destination);
        if (branch.id().equals(copy.branchId())) {
            throw new IllegalArgumentException("Choose a different destination branch.");
        }
        BookCopy moved = new BookCopy(copy.id(), copy.isbn(), branch.id());
        copies.put(moved.id(), moved);
        LOG.info(() -> "Transferred copy " + moved.id() + " to " + moved.branchId());
        return moved;
    }
}
