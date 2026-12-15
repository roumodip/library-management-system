# Library Management System

A Java terminal application for librarians. It manages titles and physical copies, patron profiles, borrowing history, branch transfers, reservations, and book recommendations. Library data is held in memory and resets when the process exits.

## Open and run

1. Open this folder in IntelliJ IDEA, VS Code, or a terminal.
2. Start with **README.md**. The application entry point is **src/main/java/library/Main.java**.
3. From the downloaded folder, run the included JAR with **Java 17 or later**.

```sh
java -jar LibraryManagementSystem.jar
```

Type `help` at the `library>` prompt for the full command list. Enter `exit` to close the application. Add `--empty` to the launch command to start without sample records.

## Build and test from source

Use a **JDK 17 or later**. The project uses the standard Java library and builds without downloading dependencies.

| Platform | Build | Build and test |
| --- | --- | --- |
| macOS or Linux | `bash build.sh` | `bash build.sh test` |
| Windows Command Prompt | `build.cmd` | `build.cmd test` |
| Windows PowerShell | `.\build.cmd` | `.\build.cmd test` |

The build writes `build/LibraryManagementSystem.jar`. Run it with `java -jar build/LibraryManagementSystem.jar`. In an IDE, set the project SDK to Java 17 or later. Mark `src/main/java` as a source root and `src/main/resources` as a resources root, then run `library.Main`.

## Try it

Start with the default sample data and enter one command per line. Pipes separate fields. Branch, copy, and patron IDs are case-sensitive.

```text
search title | dune
search author | herbert
search isbn | 978-0-441-17271-9
inventory * | available
checkout C1 | P1
reserve 9780441172719 | MAIN | P2
return C1
notifications P2
checkout C1 | P2
history P1
recommend P1 | personalized | 3
transfer C2 | MAIN
inventory MAIN | *
exit
```

The first return puts C1 on hold for P2. P2's notification identifies the branch and copy. P1's borrowing history still includes the Dune loan after its return.

## Library rules

- A `Book` is a catalog title keyed by ISBN. Each `BookCopy` has its own ID and branch. Add the title before adding physical copies. Update a title's metadata using its ISBN. ISBN searches match the normalized ISBN exactly. Title and author searches match case-insensitive substrings.
- Inventory reports `AVAILABLE`, `BORROWED`, and `ON_HOLD`. Only available copies can be removed or transferred. Remove a title after removing its copies. Returns go to the copy's branch. A loan keeps the book metadata and branch from the time of checkout.
- Reservations are first-come, first-served for a title at a specific branch. A librarian can place one when a copy is borrowed and every copy at that branch is unavailable. A return, a newly added or transferred copy, or a canceled hold can give the next patron a pickup hold. The application records a notification in that patron's in-memory inbox. The hold remains until picked up or canceled.
- Recommendations include distinct titles with an available copy anywhere in the network and exclude titles already in the patron's borrowing history. The personalized strategy adds five points for a preferred genre, three per prior loan in that genre, and two per prior loan by that author. It breaks ties by title and ISBN. The newest strategy orders by publication year, then title and ISBN.
- Java Util Logging records catalog, patron, inventory, lending, and reservation events at `INFO`. Rejected terminal commands and observer failures are logged at `WARNING`. Rotating files named `library.log.0` and `library.log.1` are written in the working directory.

## Design

| Principle | Implementation |
| --- | --- |
| Single responsibility | `Catalog` owns title metadata and search, `PatronRegistry` owns profiles, `Inventory` owns copies and branches, and `Circulation` coordinates loans and holds. |
| Open/closed | A new recommendation strategy or hold observer can be registered without editing the lending rules. |
| Liskov substitution | `Patron` implements the identity and description contract of `Person`. The CLI renders each patron through the base type's `description()` method. |
| Interface segregation | `HoldObserver` receives one event type. `RecommendationStrategy` exposes one ranking operation. |
| Dependency inversion | `RecommendationService` takes a strategy interface. Reservation publishing uses an observer interface. `Circulation` receives a Java `Clock`, which tests replace with a fixed clock. |

Domain records encapsulate immutable book, copy, branch, loan, and notification data. Services keep their mutable collections private and return immutable snapshots. **Observer** is used for hold-ready events and **Strategy** for recommendation ranking.

Maps index ISBNs, copy IDs, patron IDs, and active loans. Each patron's history is an ordered list. Reservation queues use a deque for FIFO assignment. Hash sets track preferences and previously borrowed ISBNs. The personalized ranker scores each candidate once and uses a bounded heap. Ranking takes `O(H + C log(K + 1))` time and `O(H + K)` auxiliary space, where H is history size, C is the number of candidate titles, and K is the smaller of the limit and the candidate count. Candidate selection first scans the physical inventory.

## Class diagram

```mermaid
classDiagram
    direction LR
    class Person {
        <<abstract>>
        +id() String
        +description() String
    }
    class Main {
        +main(args) void
    }
    class Catalog {
        +add(book) void
        +update(book) void
        +search(field, query) List
    }
    class Circulation {
        +checkout(copyId, patronId) Loan
        +returnCopy(copyId) Loan
        +reserve(isbn, branchId, patronId) void
        +history(patronId) List
    }
    class HoldObserver {
        <<interface>>
        +onHoldReady(event) void
    }
    class RecommendationStrategy {
        <<interface>>
        +recommend(patron, history, candidates, limit) List
    }
    Person <|-- Patron
    Main --> Catalog
    Main --> Circulation
    Main --> Inventory
    Main --> PatronRegistry
    Main --> RecommendationService
    Main --> NotificationInbox
    Catalog "1" o-- "0..*" Book
    PatronRegistry "1" o-- "0..*" Patron
    Inventory "1" o-- "0..*" Branch
    Inventory "1" o-- "0..*" BookCopy
    BookCopy --> Book : ISBN
    BookCopy --> Branch : branch ID
    Circulation --> Catalog
    Circulation --> Inventory
    Circulation --> PatronRegistry
    Circulation "1" *-- "1" Reservations
    Circulation "1" o-- "0..*" Loan
    Loan --> Book : checkout snapshot
    Loan --> BookCopy : checkout snapshot
    Loan --> Patron : patron ID
    Reservations --> HoldObserver : publishes to
    Reservations ..> HoldReady : creates
    NotificationInbox ..|> HoldObserver
    NotificationInbox "1" o-- "0..*" HoldReady
    HoldReady --> BookCopy
    HoldReady --> Book
    RecommendationService --> PatronRegistry
    RecommendationService --> Circulation
    RecommendationService --> RecommendationStrategy
    PersonalizedRecommendations ..|> RecommendationStrategy
    NewestRecommendations ..|> RecommendationStrategy
```

The integration suite covers catalog and patron changes, loan history and invalid state transitions, transfers, FIFO holds, notification delivery, observer failure isolation, and both recommendation strategies.
