# HotelHub

HotelHub is an in-memory hotel booking application with receptionist, housekeeping,
and manager console menus. Run it from the repository root so it can read `rooms.txt`.

## Build and run

Use JDK 17 or newer and Maven. Maven targets Java 17.

```text
mvn test
mvn package
java -jar target/hotelhub-1.0-SNAPSHOT.jar
java -jar target/hotelhub-1.0-SNAPSHOT.jar --date 2027-03-10
java -jar target/hotelhub-1.0-SNAPSHOT.jar --acceptance
```

In IntelliJ, import `pom.xml`, select the project JDK, and use the Maven tool
window or the shared run configurations in `.run/`. The PowerShell scripts
`build.ps1` and `run.ps1` support the bundled Maven from a standard IntelliJ
installation when Maven is absent from PATH.

## Console

- Receptionist creates bookings from the active pricing policy, takes payments,
  checks guests in and out, cancels bookings, marks no-shows, and uses Undo and Redo.
- Housekeeping lists cleaning tasks and marks rooms clean.
- Manager switches pricing and payment providers, views the audit log, and prints
  monthly occupancy and revenue. Enter a new file path to export the printed report
  as UTF-8 text.
- Choose **Run acceptance scenarios** in the main or manager menu to run Appendix A
  with independent data and fixed dates.

Standard pricing and PayFast are the defaults. Start with GlobalPay by passing
`-Dhotelhub.paymentProvider=GlobalPay` before `-jar`. The application uses the
provided payment SDK classes through its adapters. Email and SMS are printed to
the console. Restarting clears in-memory bookings, payments, tasks, and audit history.

## Monthly report conventions

Occupancy counts distinct room-nights within the selected month for pending,
confirmed, checked-in and checked-out bookings. Check-out dates are exclusive.
Capacity uses all configured rooms multiplied by the number of days in the
month. Booking revenue recognizes the full total in the check-in month for
confirmed, checked-in and checked-out bookings. Refunds are deducted in their
cancellation month.

## Design and submission

- `docs/01-integration-analysis.md` and `docs/03-section2-contract.md` describe the
  original Section 3 integration work and port.
- `docs/02-section3-guide-ar.md` and `docs/uml/` contain the Section 3 explanation
  and diagrams. The final submission diagram must cover the entire application.
- `docs/04-ai-and-contribution.md` is a draft for the final contribution and AI
  statements. Update it with the team's actual work and tool usage.
- The final design PDF also needs the legacy diagnosis (at least ten issues
  covering all five SOLID principles and three code examples), complete UML,
  justification of every required pattern including Command, and the one-page
  Change Impact Report for the instructor's change request.
- The submission requires the Git repository link and the design PDF. Use
  reviewed pull requests and tag the versions before and after the instructor's
  change as `v1.0` and `v1.1`, respectively.
