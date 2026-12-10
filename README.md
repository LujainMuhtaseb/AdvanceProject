<<<<<<< HEAD
# HotelHub

Advanced Software Engineering - Final Project, An-Najah National University.

## Build and run

Requires Java 17+ and Maven. Run from the project root (so `rooms.txt` and `hotelhub.properties` are found):

    mvn compile
    mvn exec:java

## Structure

| Package | File | Owner | Contents |
|---|---|---|---|
| `com.hotelhub` | `Main` | Team | Composition root (dependency injection) |
| `common` | `Common` | Team | Observer interface, event types, exceptions |
| `common` | `AcceptanceScenarios` | Team | Appendix A scenarios |
| `rooms` | `Rooms` | Member 1 | Room model, Factory Method, RoomLoader, repository |
| `rooms` | `Housekeeping` | Member 1 | Tasks, HousekeepingService, listener, menu, report |
| `booking` | `Bookings` | Member 2 | Email, DateRange, Guest, Booking, Builder, State, repository, service |
| `booking` | `BookingLifecycle` | Member 2 | Command + undo/redo, audit log, console menus |
| `pricing` | `Pricing` | Member 3 | Money, Decorator, pricing and refund Strategy |
| `pricing` | `Payments` | Member 3 | Adapters, PaymentService, email/SMS listeners, manager menu |
| `com.thirdparty` | SDK | - | Payment SDK (DO NOT MODIFY) |

Every class is a `public static` nested class. Use them from other files with, e.g.:

    import com.hotelhub.rooms.Rooms.*;
=======
# AdvanceProject
>>>>>>> d00201d15f43d88805e3d3d1e9564b205cad3e82
