# HotelHub - Section 3: Booking Lifecycle & Operations

هذا مشروع الأدفانس HotelHub، مبني على ريبو الفريق
`https://github.com/kareem-badawi77/HotelHub.git`.
الفرع: `feature/booking-operations`.

## Open in IntelliJ IDEA

1. File > Open, then select this folder or `pom.xml` and open it as a project.
2. Load the Maven project if IntelliJ prompts you.
3. Select a JDK 17 or newer. The Maven compiler targets Java 17.
4. Open `src/hotelhub/Main.java` and run `Main.main()`.
5. Working directory must be the project root (the folder containing `rooms.txt`).

Shared run configurations in `.run/` provide the console, a fixed demo date and
the acceptance runner. For a deterministic check-in demo, use
`--date 2027-03-10` as the program arguments.

## Build and run

```text
mvn test
mvn package
java -jar target/hotelhub-1.0-SNAPSHOT.jar
java -jar target/hotelhub-1.0-SNAPSHOT.jar --date 2027-03-10
java -jar target/hotelhub-1.0-SNAPSHOT.jar --acceptance
```

If `mvn` is not on PATH, IntelliJ's Maven tool window can run `test` and `package`
using its bundled Maven. The PowerShell helpers `build.ps1` and `run.ps1`
also find the bundled Maven from a standard JetBrains installation.

## Implemented here

- Six State classes authorize payment, check-in, checkout, cancellation and no-show.
- Half-open booking date ranges prevent overlaps and allow same-day changeovers.
- Email, optional SMS, housekeeping and audit observers receive booking events.
- Four receptionist commands with multi-level undo/redo restore the booking,
  room and cleaning task, and audit successful and rejected actions.
- Paid-refund cancellations cannot be undone.
- Housekeeping lists tasks and completes cleaning to make a room AVAILABLE.
- Section 3 role menus and L1-L8 / U1-U3 expected-versus-actual runner.
- 41 JUnit tests, including those 11 acceptance scenarios and failure/edge cases.

## Integration status

**This is the Section 3 feature, not the team's completed final project.**

PaymentOperations is the proposed Section 2 integration port. The current console
uses `SimulatedPaymentOperations`: no real payment SDK or refund strategy runs.
Enter an already-calculated total from Section 2; Section 3 stores it unchanged.
The interactive simulation's refund is fixed at 0.00. U3 supplies a scripted
174.00 refund receipt to verify that a paid cancellation cannot be undone.
Email/SMS are printed to the console, not sent to real recipients.

P1-P5, Y1-Y3 and refund calculations must be verified after Section 2 integration.
Monthly reports, the complete team UML/design document and the instructor's
future change request remain shared team deliverables.

Shared classes were not duplicated. The small integration changes to Booking,
BookingRepository and InMemoryBookingRepository, plus Main wiring, are documented
in `docs/01-integration-analysis.md` for review before merging.

## Files to read

- `docs/01-integration-analysis.md`: verified existing APIs and required changes.
- `docs/02-section3-guide-ar.md`: شرح عربي للتصميم وكيفية مناقشته.
- `docs/03-section2-contract.md`: exact financial integration contract.
- `docs/04-ai-and-contribution.md`: honest AI/contribution draft for the final document.
- `docs/uml/`: hand-authored PlantUML diagrams for this section.

The application is an in-memory, single-user console program. Restarting clears
bookings/history/audit/tasks. A failed email/SMS observer is audited without
rolling back a successful business operation. Undo/redo rejects stale snapshots
after cleaning or another conflicting operation; it never reissues a payment.

All changes are on a local feature branch. Review the shared API additions with
the team leader, then push this branch and create a PR; do not push to main.
