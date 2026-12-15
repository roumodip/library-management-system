package library;

@FunctionalInterface
public interface HoldObserver {
    void onHoldReady(HoldReady event);
}
