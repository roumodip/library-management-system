package library;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

public final class PatronRegistry {
    private static final Logger LOG = Logger.getLogger(PatronRegistry.class.getName());
    private final Map<String, Patron> patrons = new LinkedHashMap<>();

    public void add(Patron patron) {
        if (patrons.putIfAbsent(patron.id(), patron) != null) {
            throw new IllegalArgumentException("Patron ID already exists: " + patron.id());
        }
        LOG.info(() -> "Registered patron " + patron.id());
    }

    public void update(Patron patron) {
        require(patron.id());
        patrons.put(patron.id(), patron);
        LOG.info(() -> "Updated patron " + patron.id());
    }

    public Patron require(String id) {
        Patron patron = patrons.get(Checks.text(id, "Patron ID"));
        if (patron == null) {
            throw new IllegalArgumentException("Unknown patron: " + id);
        }
        return patron;
    }

    public List<Patron> list() {
        return List.copyOf(patrons.values());
    }
}
