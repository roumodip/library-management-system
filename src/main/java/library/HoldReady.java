package library;

import java.time.Instant;

public record HoldReady(String patronId, BookCopy copy, Book book, Instant notifiedAt) {}
