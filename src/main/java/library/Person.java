package library;

public abstract class Person {
    private final String id;
    private final String name;
    private final String email;

    protected Person(String id, String name, String email) {
        this.id = Checks.text(id, "Person ID");
        this.name = Checks.text(name, "Name");
        this.email = Checks.text(email, "Email");
        if (!this.email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) {
            throw new IllegalArgumentException("Enter a valid email address.");
        }
    }

    public final String id() { return id; }
    public final String name() { return name; }
    public final String email() { return email; }

    public abstract String description();
}
