package library;

public record Branch(String id, String name) {
    public Branch {
        id = Checks.text(id, "Branch ID");
        name = Checks.text(name, "Branch name");
    }
}
