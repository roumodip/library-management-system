package library;

public record BookCopy(String id, String isbn, String branchId) {
    public BookCopy {
        id = Checks.text(id, "Copy ID");
        isbn = Checks.isbn(isbn);
        branchId = Checks.text(branchId, "Branch ID");
    }
}
