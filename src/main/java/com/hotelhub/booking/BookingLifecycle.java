
package com.hotelhub.booking;

import com.hotelhub.booking.Bookings.Booking;
import com.hotelhub.booking.Bookings.BookingBuilder;
import com.hotelhub.booking.Bookings.BookingService;
import com.hotelhub.booking.Bookings.BookingStatus;
import com.hotelhub.booking.Bookings.DateRange;
import com.hotelhub.booking.Bookings.Email;
import com.hotelhub.booking.Bookings.Guest;
import com.hotelhub.booking.Bookings.MembershipLevel;

import com.hotelhub.common.Common.BookingEventListener;
import com.hotelhub.common.Common.BookingEventType;
import com.hotelhub.common.Common.InvalidBookingException;
import com.hotelhub.common.Common.UndoNotAllowedException;

import com.hotelhub.rooms.Rooms.Room;
import com.hotelhub.rooms.Rooms.RoomRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Scanner;

/**
 * Owner: Member 2 - COMMAND, undo/redo, audit log and console menus.
 *
 * Use with:
 * import com.hotelhub.booking.BookingLifecycle.*;
 */
public final class BookingLifecycle {

    private BookingLifecycle() {
    }

    // =====================================================
    // SUPPORTING PORTS
    // =====================================================

    public interface HousekeepingTaskPort {

        void onCheckOut(Room room, Booking booking);

        void onUndoCheckOut(Room room, Booking booking);
    }

    public interface ExternalMenusPort {

        void openHousekeepingMenu(Scanner scanner);

        void openManagerMenu(Scanner scanner);

        void runAcceptanceScenarios();
    }

    // =====================================================
    // COMMAND PATTERN
    // =====================================================

    public interface Command {

        void execute();

        void undo();

        String description();
    }

    // =====================================================
    // CREATE BOOKING COMMAND
    // =====================================================

    /**
     * Creates a booking.
     *
     * Undo removes it.
     * Redo restores the SAME booking object and ID.
     */
    public static class CreateBookingCommand implements Command {

        private final BookingService bookingService;
        private final Bookings.BookingRepository bookingRepository;
        private final BookingBuilder builder;

        private Booking createdBooking;

        public CreateBookingCommand(
                BookingService bookingService,
                Bookings.BookingRepository bookingRepository,
                BookingBuilder builder) {

            this.bookingService =
                    Objects.requireNonNull(bookingService);

            this.bookingRepository =
                    Objects.requireNonNull(bookingRepository);

            this.builder =
                    Objects.requireNonNull(builder);
        }

        public Booking createdBooking() {
            return createdBooking;
        }

        @Override
        public void execute() {

            if (createdBooking == null) {

                createdBooking =
                        bookingService.createBooking(builder);

            } else {

                // Restore the same booking instead of generating a new ID.
                bookingRepository.save(createdBooking);
            }
        }

        @Override
        public void undo() {

            if (createdBooking == null) {

                throw new UndoNotAllowedException(
                        "Cannot undo creation: booking was not created."
                );
            }

            Booking current = bookingRepository
                    .findById(createdBooking.id())
                    .orElseThrow(() ->
                            new UndoNotAllowedException(
                                    "Booking does not exist: "
                                            + createdBooking.id()
                            )
                    );

            if (current.status() != BookingStatus.PENDING) {

                throw new UndoNotAllowedException(
                        "Cannot undo creation because booking status is "
                                + current.status()
                                + ". Only PENDING bookings can be removed."
                );
            }

            bookingRepository.remove(current.id());
        }

        @Override
        public String description() {

            String target = createdBooking == null
                    ? "new booking"
                    : createdBooking.id();

            return "CreateBooking(" + target + ")";
        }
    }

    // =====================================================
    // CHECK-IN COMMAND
    // =====================================================

    public static class CheckInCommand implements Command {

        private final BookingService bookingService;
        private final String bookingId;

        public CheckInCommand(
                BookingService bookingService,
                String bookingId) {

            this.bookingService =
                    Objects.requireNonNull(bookingService);

            this.bookingId =
                    Objects.requireNonNull(bookingId);
        }

        @Override
        public void execute() {

            bookingService.checkIn(bookingId);
        }

        @Override
        public void undo() {

            Booking booking =
                    bookingService.findBooking(bookingId);

            if (booking.status() != BookingStatus.CHECKED_IN) {

                throw new UndoNotAllowedException(
                        "Cannot undo CheckIn for booking "
                                + bookingId
                                + ". Current status: "
                                + booking.status()
                );
            }

            /*
             * This operation:
             * 1. Changes booking state back to CONFIRMED.
             * 2. Changes room status from OCCUPIED to AVAILABLE.
             * 3. Notifies registered listeners.
             */
            booking.undoCheckIn();
        }

        @Override
        public String description() {
            return "CheckIn(" + bookingId + ")";
        }
    }

    // =====================================================
    // CHECK-OUT COMMAND
    // =====================================================

    public static class CheckOutCommand implements Command {

        private final BookingService bookingService;
        private final String bookingId;

        private final HousekeepingTaskPort housekeepingTaskPort;

        public CheckOutCommand(
                BookingService bookingService,
                String bookingId) {

            this(
                    bookingService,
                    bookingId,
                    null
            );
        }

        public CheckOutCommand(
                BookingService bookingService,
                String bookingId,
                HousekeepingTaskPort housekeepingTaskPort) {

            this.bookingService =
                    Objects.requireNonNull(bookingService);

            this.bookingId =
                    Objects.requireNonNull(bookingId);

            this.housekeepingTaskPort =
                    housekeepingTaskPort;
        }

        @Override
        public void execute() {

            Booking booking =
                    bookingService.findBooking(bookingId);

            if (booking.status() != BookingStatus.CHECKED_IN) {

                throw new UndoNotAllowedException(
                        "Cannot check out booking "
                                + bookingId
                                + " because its status is "
                                + booking.status()
                );
            }

            // First change the booking and room state.
            bookingService.checkOut(bookingId);

            /*
             * Then create the housekeeping task.
             * If task creation fails, restore the previous state.
             */
            try {

                if (housekeepingTaskPort != null) {

                    housekeepingTaskPort.onCheckOut(
                            booking.room(),
                            booking
                    );
                }

            } catch (RuntimeException ex) {

                booking.undoCheckOut();

                throw ex;
            }
        }

        @Override
        public void undo() {

            Booking booking =
                    bookingService.findBooking(bookingId);

            if (booking.status() != BookingStatus.CHECKED_OUT) {

                throw new UndoNotAllowedException(
                        "Cannot undo CheckOut for booking "
                                + bookingId
                                + ". Current status: "
                                + booking.status()
                );
            }

            /*
             * Restore booking and room:
             * CHECKED_OUT -> CHECKED_IN
             * DIRTY -> OCCUPIED
             */
            booking.undoCheckOut();

            /*
             * Remove/reverse the housekeeping task.
             */
            try {

                if (housekeepingTaskPort != null) {

                    housekeepingTaskPort.onUndoCheckOut(
                            booking.room(),
                            booking
                    );
                }

            } catch (RuntimeException ex) {

                /*
                 * Restore checkout if housekeeping reversal fails.
                 */
                bookingService.checkOut(bookingId);

                throw ex;
            }
        }

        @Override
        public String description() {
            return "CheckOut(" + bookingId + ")";
        }
    }

    // =====================================================
    // CANCEL BOOKING COMMAND
    // =====================================================

    public static class CancelBookingCommand implements Command {

        private final BookingService bookingService;
        private final String bookingId;

        private BookingStatus previousStatus;

        public CancelBookingCommand(
                BookingService bookingService,
                String bookingId) {

            this.bookingService =
                    Objects.requireNonNull(bookingService);

            this.bookingId =
                    Objects.requireNonNull(bookingId);
        }

        @Override
        public void execute() {

            Booking booking =
                    bookingService.findBooking(bookingId);

            previousStatus = booking.status();

            if (previousStatus != BookingStatus.PENDING
                    && previousStatus != BookingStatus.CONFIRMED) {

                throw new UndoNotAllowedException(
                        "Cannot cancel booking with status "
                                + previousStatus
                );
            }

            bookingService.cancel(bookingId);
        }

        @Override
        public void undo() {

            Booking booking =
                    bookingService.findBooking(bookingId);

            if (booking.status() != BookingStatus.CANCELLED) {

                throw new UndoNotAllowedException(
                        "Cannot undo cancellation. Current status: "
                                + booking.status()
                );
            }

            /*
             * Cancellation cannot be undone if a refund
             * has already been paid.
             */
            if (booking.isRefundPaid()) {

                throw new UndoNotAllowedException(
                        "Cannot undo cancellation because a refund "
                                + "has already been paid."
                );
            }

            if (previousStatus == BookingStatus.PENDING) {

                booking.restorePendingAfterUndoCancellation();

            } else if (previousStatus == BookingStatus.CONFIRMED) {

                booking.restoreConfirmedAfterUndoCancellation();

            } else {

                throw new UndoNotAllowedException(
                        "Unsupported previous booking status: "
                                + previousStatus
                );
            }
        }

        @Override
        public String description() {
            return "CancelBooking(" + bookingId + ")";
        }
    }

    // =====================================================
    // COMMAND HISTORY - INVOKER
    // =====================================================

    public static class CommandHistory {

        private final Deque<Command> undoStack =
                new ArrayDeque<>();

        private final Deque<Command> redoStack =
                new ArrayDeque<>();

        private final AuditLog auditLog;

        public CommandHistory(AuditLog auditLog) {

            this.auditLog =
                    Objects.requireNonNull(auditLog);
        }

        public void execute(Command command) {

            Objects.requireNonNull(command);

            try {

                command.execute();

                undoStack.push(command);

                // A new operation clears the redo history.
                redoStack.clear();

                auditLog.record(
                        "EXECUTE " + command.description()
                );

            } catch (RuntimeException ex) {

                auditLog.record(
                        "FAILED EXECUTE "
                                + command.description()
                                + " | Reason: "
                                + ex.getMessage()
                );

                throw ex;
            }
        }

        public void undo() {

            if (undoStack.isEmpty()) {

                throw new UndoNotAllowedException(
                        "Nothing to undo."
                );
            }

            // Peek first. Remove only after successful undo.
            Command command = undoStack.peek();

            try {

                command.undo();

                undoStack.pop();

                redoStack.push(command);

                auditLog.record(
                        "UNDO " + command.description()
                );

            } catch (RuntimeException ex) {

                auditLog.record(
                        "FAILED UNDO "
                                + command.description()
                                + " | Reason: "
                                + ex.getMessage()
                );

                throw ex;
            }
        }

        public void redo() {

            if (redoStack.isEmpty()) {

                throw new UndoNotAllowedException(
                        "Nothing to redo."
                );
            }

            // Peek first. Do not remove until execution succeeds.
            Command command = redoStack.peek();

            try {

                command.execute();

                redoStack.pop();

                undoStack.push(command);

                auditLog.record(
                        "REDO " + command.description()
                );

            } catch (RuntimeException ex) {

                auditLog.record(
                        "FAILED REDO "
                                + command.description()
                                + " | Reason: "
                                + ex.getMessage()
                );

                throw ex;
            }
        }

        public boolean canUndo() {
            return !undoStack.isEmpty();
        }

        public boolean canRedo() {
            return !redoStack.isEmpty();
        }
    }

    // =====================================================
    // AUDIT LOG
    // =====================================================

    public static class AuditLog {

        private final Clock clock;

        private final List<String> entries =
                new ArrayList<>();

        public AuditLog(Clock clock) {

            this.clock =
                    Objects.requireNonNull(clock);
        }

        public void record(String message) {

            Objects.requireNonNull(message);

            Instant now = Instant.now(clock);

            entries.add(
                    "[" + now + "] " + message
            );
        }

        public List<String> entries() {

            return List.copyOf(entries);
        }
    }

    // =====================================================
    // OBSERVER - AUDIT LOG LISTENER
    // =====================================================

    public static class AuditLogListener
            implements BookingEventListener {

        private final AuditLog auditLog;

        public AuditLogListener(AuditLog auditLog) {

            this.auditLog =
                    Objects.requireNonNull(auditLog);
        }

        @Override
        public void onEvent(
                BookingEventType type,
                Booking booking) {

            auditLog.record(
                    "EVENT " + type
                            + " | Booking=" + booking.id()
                            + " | Room=" + booking.room().getNumber()
                            + " | Guest=" + booking.guest().name()
                            + " | Status=" + booking.status()
            );
        }
    }

    // =====================================================
    // MAIN CONSOLE MENU
    // =====================================================

    public static class ConsoleMenu {

        private final ReceptionistMenu receptionistMenu;

        private final ExternalMenusPort externalMenus;

        private final AuditLog auditLog;

        public ConsoleMenu(
                ReceptionistMenu receptionistMenu,
                ExternalMenusPort externalMenus,
                AuditLog auditLog) {

            this.receptionistMenu =
                    Objects.requireNonNull(receptionistMenu);

            this.externalMenus =
                    Objects.requireNonNull(externalMenus);

            this.auditLog =
                    Objects.requireNonNull(auditLog);
        }

        public void start(Scanner scanner) {

            Objects.requireNonNull(scanner);

            boolean running = true;

            while (running) {

                System.out.println(
                        "\n================ HOTELHUB MAIN MENU ================"
                );

                System.out.println("1. Receptionist Menu");
                System.out.println("2. Housekeeping Menu");
                System.out.println("3. Manager Menu");
                System.out.println("4. Run acceptance scenarios");
                System.out.println("5. View Audit Log");
                System.out.println("0. Exit");

                System.out.print("Select option: ");

                String choice =
                        scanner.nextLine().trim();

                try {

                    switch (choice) {

                        case "1" ->
                                receptionistMenu.open(scanner);

                        case "2" ->
                                externalMenus.openHousekeepingMenu(scanner);

                        case "3" ->
                                externalMenus.openManagerMenu(scanner);

                        case "4" ->
                                externalMenus.runAcceptanceScenarios();

                        case "5" ->
                                printAuditLog();

                        case "0" ->
                                running = false;

                        default ->
                                System.out.println("Invalid choice.");
                    }

                } catch (RuntimeException ex) {

                    System.out.println(
                            "Error: " + ex.getMessage()
                    );
                }
            }
        }

        private void printAuditLog() {

            List<String> log = auditLog.entries();

            if (log.isEmpty()) {

                System.out.println("Audit log is empty.");

                return;
            }

            System.out.println("--- Audit Log ---");

            for (String line : log) {
                System.out.println(line);
            }
        }
    }

    // =====================================================
    // RECEPTIONIST MENU
    // =====================================================

    public static class ReceptionistMenu {

        private final BookingService bookingService;

        private final Bookings.BookingRepository bookingRepository;

        private final RoomRepository roomRepository;

        private final CommandHistory commandHistory;

        private final HousekeepingTaskPort housekeepingTaskPort;

        private final List<BookingEventListener> defaultListeners;

        /*
         * Guests are kept in this menu instance.
         * A persistent GuestRepository can replace this map later.
         */
        private final Map<String, Guest> guestsByEmail =
                new LinkedHashMap<>();

        public ReceptionistMenu(
                BookingService bookingService,
                Bookings.BookingRepository bookingRepository,
                RoomRepository roomRepository,
                CommandHistory commandHistory) {

            this(
                    bookingService,
                    bookingRepository,
                    roomRepository,
                    commandHistory,
                    null,
                    List.of()
            );
        }

        public ReceptionistMenu(
                BookingService bookingService,
                Bookings.BookingRepository bookingRepository,
                RoomRepository roomRepository,
                CommandHistory commandHistory,
                HousekeepingTaskPort housekeepingTaskPort,
                List<BookingEventListener> defaultListeners) {

            this.bookingService =
                    Objects.requireNonNull(bookingService);

            this.bookingRepository =
                    Objects.requireNonNull(bookingRepository);

            this.roomRepository =
                    Objects.requireNonNull(roomRepository);

            this.commandHistory =
                    Objects.requireNonNull(commandHistory);

            this.housekeepingTaskPort =
                    housekeepingTaskPort;

            this.defaultListeners =
                    defaultListeners == null
                            ? List.of()
                            : List.copyOf(defaultListeners);
        }

        public void open(Scanner scanner) {

            Objects.requireNonNull(scanner);

            boolean back = false;

            while (!back) {

                System.out.println("\n--- Receptionist Menu ---");

                System.out.println("1. Register guest");
                System.out.println("2. Create booking");
                System.out.println("3. Pay booking");
                System.out.println("4. Check-in booking");
                System.out.println("5. Check-out booking");
                System.out.println("6. Cancel booking");
                System.out.println("7. Mark booking as NO_SHOW");
                System.out.println("8. Undo");
                System.out.println("9. Redo");
                System.out.println("10. List all bookings");
                System.out.println("0. Back to Main Menu");

                System.out.print("Select option: ");

                String choice =
                        scanner.nextLine().trim();

                try {

                    switch (choice) {

                        case "1" ->
                                registerGuest(scanner);

                        case "2" ->
                                createBooking(scanner);

                        case "3" -> {

                            System.out.print("Booking ID: ");

                            bookingService.pay(
                                    scanner.nextLine().trim()
                            );

                            System.out.println("Payment processed.");
                        }

                        case "4" -> {

                            System.out.print("Booking ID: ");

                            String id =
                                    scanner.nextLine().trim();

                            commandHistory.execute(
                                    new CheckInCommand(
                                            bookingService,
                                            id
                                    )
                            );

                            System.out.println("Checked in.");
                        }

                        case "5" -> {

                            System.out.print("Booking ID: ");

                            String id =
                                    scanner.nextLine().trim();

                            commandHistory.execute(
                                    new CheckOutCommand(
                                            bookingService,
                                            id,
                                            housekeepingTaskPort
                                    )
                            );

                            System.out.println("Checked out.");
                        }

                        case "6" -> {

                            System.out.print("Booking ID: ");

                            String id =
                                    scanner.nextLine().trim();

                            commandHistory.execute(
                                    new CancelBookingCommand(
                                            bookingService,
                                            id
                                    )
                            );

                            System.out.println("Booking cancelled.");
                        }

                        case "7" -> {

                            System.out.print("Booking ID: ");

                            bookingService.markNoShow(
                                    scanner.nextLine().trim()
                            );

                            System.out.println("Marked as NO_SHOW.");
                        }

                        case "8" -> {

                            commandHistory.undo();

                            System.out.println("Undo completed.");
                        }

                        case "9" -> {

                            commandHistory.redo();

                            System.out.println("Redo completed.");
                        }

                        case "10" ->
                                listBookings();

                        case "0" ->
                                back = true;

                        default ->
                                System.out.println("Invalid option.");
                    }

                } catch (RuntimeException ex) {

                    System.out.println(
                            "Action failed: " + ex.getMessage()
                    );
                }
            }
        }

        // =================================================
        // REGISTER GUEST
        // =================================================

        private void registerGuest(Scanner scanner) {

            System.out.print("Guest name: ");

            String name =
                    scanner.nextLine().trim();

            System.out.print("Guest email: ");

            Email email = new Email(
                    scanner.nextLine().trim()
            );

            String emailKey = email.value();

            if (guestsByEmail.containsKey(emailKey)) {

                throw new InvalidBookingException(
                        "A guest with this email is already registered."
                );
            }

            System.out.print(
                    "Phone (optional, press Enter to skip): "
            );

            String rawPhone =
                    scanner.nextLine().trim();

            Optional<String> phone = rawPhone.isEmpty()
                    ? Optional.empty()
                    : Optional.of(rawPhone);

            System.out.print(
                    "Membership (REGULAR / SILVER / GOLD): "
            );

            MembershipLevel level =
                    MembershipLevel.valueOf(
                            scanner.nextLine()
                                    .trim()
                                    .toUpperCase()
                    );

            Guest guest = new Guest(
                    name,
                    email,
                    phone,
                    level
            );

            guestsByEmail.put(emailKey, guest);

            System.out.println(
                    "Guest registered: "
                            + guest.name()
                            + " ("
                            + guest.email()
                            + ")"
            );
        }

        // =================================================
        // CREATE BOOKING
        // =================================================

        private void createBooking(Scanner scanner) {

            System.out.print("Guest email: ");

            String emailKey =
                    scanner.nextLine()
                            .trim()
                            .toLowerCase();

            Guest guest =
                    guestsByEmail.get(emailKey);

            if (guest == null) {

                throw new InvalidBookingException(
                        "Guest not registered for email: "
                                + emailKey
                );
            }

            System.out.print("Room number: ");

            String roomNumber =
                    scanner.nextLine().trim();

            Room room = roomRepository
                    .findByNumber(roomNumber)
                    .orElseThrow(() ->
                            new InvalidBookingException(
                                    "Room not found: " + roomNumber
                            )
                    );

            System.out.print(
                    "Check-in date (YYYY-MM-DD): "
            );

            LocalDate checkIn =
                    LocalDate.parse(
                            scanner.nextLine().trim()
                    );

            System.out.print(
                    "Check-out date (YYYY-MM-DD): "
            );

            LocalDate checkOut =
                    LocalDate.parse(
                            scanner.nextLine().trim()
                    );

            DateRange range = new DateRange(
                    checkIn,
                    checkOut
            );

            System.out.print("Extra bed (y/n): ");

            boolean extraBed =
                    scanner.nextLine()
                            .trim()
                            .equalsIgnoreCase("y");

            System.out.print("Airport pickup (y/n): ");

            boolean pickup =
                    scanner.nextLine()
                            .trim()
                            .equalsIgnoreCase("y");

            System.out.print("Late checkout (y/n): ");

            boolean lateCheckout =
                    scanner.nextLine()
                            .trim()
                            .equalsIgnoreCase("y");

            System.out.print("Special requests: ");

            String special =
                    scanner.nextLine().trim();

            BookingBuilder builder =
                    new BookingBuilder()
                            .guest(guest)
                            .room(room)
                            .dateRange(range)
                            .extraBed(extraBed)
                            .airportPickup(pickup)
                            .lateCheckout(lateCheckout)
                            .specialRequests(special);

            CreateBookingCommand command =
                    new CreateBookingCommand(
                            bookingService,
                            bookingRepository,
                            builder
                    );

            commandHistory.execute(command);

            Booking created = command.createdBooking();

            /*
             * Register listeners for future booking events.
             */
            for (BookingEventListener listener : defaultListeners) {
                created.addListener(listener);
            }

            System.out.println(
                    "Booking created with ID: "
                            + created.id()
                            + " | Total: "
                            + created.total()
            );
        }

        // =================================================
        // LIST BOOKINGS
        // =================================================

        private void listBookings() {

            List<Booking> list =
                    bookingService.getAllBookings();

            if (list.isEmpty()) {

                System.out.println("No bookings found.");

                return;
            }

            for (Booking booking : list) {

                System.out.println(
                        "ID=" + booking.id()
                                + " | Guest=" + booking.guest().name()
                                + " | Room=" + booking.room().getNumber()
                                + " | Dates=" + booking.dateRange()
                                + " | Status=" + booking.status()
                                + " | Total=" + booking.total()
                );
            }
        }
    }
}
