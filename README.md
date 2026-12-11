# HotelHub
A hotel booking system for **Nablus Grand Hotel**, rebuilt from a legacy codebase using clean object-oriented Java, SOLID principles and design patterns.

Final project – Advanced Software Engineering.

---

## Requirements

- Java 17 or newer
- Maven 3.8+

Check your versions:

```bash
java -version
mvn -version
```

## Build and run

Run all commands from the project root (the folder that contains `pom.xml`), so the program can find `rooms.txt` and `hotelhub.properties`.

```bash
mvn compile
mvn exec:java
```

**From VS Code:** install the *Extension Pack for Java*, open `src/main/java/com/hotelhub/Main.java` and click **Run** above the `main` method.

## Configuration

| File | Purpose |
|---|---|
| `rooms.txt` | Hotel rooms, one per line: `TYPE;NUMBER[;STATUS]` (status defaults to `AVAILABLE`). Lines starting with `#` are comments. |
| `hotelhub.properties` | `payment.provider` = `PAYFAST` or `GLOBALPAY` – the payment provider used at startup. The manager can switch it at runtime. |

## Using the system

The console menu offers three roles:

| Role | What it can do |
|---|---|
| **Receptionist** | Register guests, create bookings (with extras), pay, check in, check out, cancel, mark no-show, **Undo / Redo** |
| **Housekeeping** | List cleaning tasks, mark a room as cleaned |
| **Manager** | Switch pricing policy (Standard / Ramadan Offer), switch payment provider (PayFast / GlobalPay), monthly occupancy and revenue report |

The main menu also has **Run acceptance scenarios**, which runs every scenario from Appendix A and prints the actual result next to the expected one.

## Project structure

```
src/main/java/
├── com/hotelhub/
│   ├── Main.java                    composition root (dependency injection)
│   ├── common/
│   │   ├── Common.java              shared exceptions + Observer interface
│   │   └── AcceptanceScenarios.java Appendix A scenarios
│   ├── rooms/
│   │   ├── Rooms.java               rooms, Factory Method, room loader
│   │   └── Housekeeping.java        housekeeping tasks, monthly report
│   ├── booking/
│   │   ├── Bookings.java            guests, bookings, Builder, State
│   │   └── BookingLifecycle.java    Command (undo/redo), audit log, menus
│   └── pricing/
│       ├── Pricing.java             Money, Decorator, pricing & refund Strategy
│       └── Payments.java            Adapter, payments, notifications
└── com/thirdparty/                  payment SDK (provided – not modified)
```

## Design patterns

| Pattern | Used for | Location |
|---|---|---|
| Factory Method | Creating rooms from `rooms.txt` | `rooms/Rooms.java` |
| Builder | Creating bookings with optional extras | `booking/Bookings.java` |
| State | Booking lifecycle | `booking/Bookings.java` |
| Command | Receptionist actions with undo / redo | `booking/BookingLifecycle.java` |
| Strategy | Pricing policies and refund policies | `pricing/Pricing.java` |
| Decorator | Extras (extra bed, airport pickup, late checkout) | `pricing/Pricing.java` |
| Adapter | PayFast and GlobalPay payment providers | `pricing/Payments.java` |
| Observer | Email, SMS, housekeeping and audit notifications | `common/Common.java` + listeners |

## Team

| Member | Responsibility |
|---|---|
| Amal | Rooms & Housekeeping |
| Batool | Booking Management |
| Lujain | Pricing & Payments |

## Git workflow

- Each member works on her own branch and merges into `main` through a pull request reviewed by another member.
- `v1.0` – before the change request.
- `v1.1` – after the change request.