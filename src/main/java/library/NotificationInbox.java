package library;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class NotificationInbox implements HoldObserver {
    private final Map<String, List<HoldReady>> messages = new HashMap<>();

    @Override
    public void onHoldReady(HoldReady event) {
        messages.computeIfAbsent(event.patronId(), id -> new ArrayList<>()).add(event);
    }

    public List<HoldReady> messages(String patronId) {
        return List.copyOf(messages.getOrDefault(patronId, List.of()));
    }
}
