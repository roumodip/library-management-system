package library;

import java.time.Year;

public record Book(String isbn, String title, String author, int publicationYear, String genre) {
    public Book {
        isbn = Checks.isbn(isbn);
        title = Checks.text(title, "Title");
        author = Checks.text(author, "Author");
        genre = Checks.text(genre, "Genre");
        if (publicationYear < 1 || publicationYear > Year.now().getValue()) {
            throw new IllegalArgumentException("Enter a publication year between 1 and the current year.");
        }
    }
}
