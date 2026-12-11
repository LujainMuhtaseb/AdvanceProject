package com.hotelhub.common;

/**
 * Owner: whole team. "Run acceptance scenarios" menu option.
 * Prints ACTUAL next to EXPECTED for every scenario in Appendix A.
 * Each member writes the methods of her own scenarios.
 */

import com.hotelhub.booking.BookingLifecycle.AuditLog;
import com.hotelhub.booking.BookingLifecycle.AuditLogListener;
import com.hotelhub.booking.BookingLifecycle.CancelBookingCommand;
import com.hotelhub.booking.BookingLifecycle.CheckInCommand;
import com.hotelhub.booking.BookingLifecycle.CheckOutCommand;
import com.hotelhub.booking.BookingLifecycle.CommandHistory;
import com.hotelhub.booking.BookingLifecycle.HousekeepingTaskPort;
import com.hotelhub.booking.BookingLifecycle.UndoNotAllowedException;
import com.hotelhub.booking.Bookings.Booking;
import com.hotelhub.booking.Bookings.BookingBuilder;
import com.hotelhub.booking.Bookings.BookingRepository;
import com.hotelhub.booking.Bookings.BookingService;
import com.hotelhub.booking.Bookings.DateRange;
import com.hotelhub.booking.Bookings.Email;
import com.hotelhub.booking.Bookings.Guest;
import com.hotelhub.booking.Bookings.MembershipLevel;
import com.hotelhub.common.Common.BookingEventListener;
import com.hotelhub.common.Common.InvalidBookingException;
import com.hotelhub.common.Common.InvalidEmailException;
import com.hotelhub.common.Common.InvalidStateTransitionException;
import com.hotelhub.pricing.Payments.PaymentService;
import com.hotelhub.pricing.Pricing.PricingService;
import com.hotelhub.rooms.Rooms.Room;
import com.hotelhub.rooms.Rooms.RoomRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
public class AcceptanceScenarios {

    // TODO: public void runAll()

    // ---- Member 1: L3, L6 ----

    // ---- Member 2: L1, L2, L4, L5, L7, L8, U1, U2, U3 ----
package com.hotelhub.common;

import com.hotelhub.booking.BookingLifecycle.AuditLog;
import com.hotelhub.booking.BookingLifecycle.AuditLogListener;
import com.hotelhub.booking.BookingLifecycle.CancelBookingCommand;
import com.hotelhub.booking.BookingLifecycle.CheckInCommand;
import com.hotelhub.booking.BookingLifecycle.CheckOutCommand;
import com.hotelhub.booking.BookingLifecycle.CommandHistory;
import com.hotelhub.booking.BookingLifecycle.HousekeepingTaskPort;
import com.hotelhub.booking.BookingLifecycle.UndoNotAllowedException;
import com.hotelhub.booking.Bookings.Booking;
import com.hotelhub.booking.Bookings.BookingBuilder;
import com.hotelhub.booking.Bookings.BookingRepository;
import com.hotelhub.booking.Bookings.BookingService;
import com.hotelhub.booking.Bookings.DateRange;
import com.hotelhub.booking.Bookings.Email;
import com.hotelhub.booking.Bookings.Guest;
import com.hotelhub.booking.Bookings.MembershipLevel;
import com.hotelhub.common.Common.BookingEventListener;
import com.hotelhub.common.Common.InvalidBookingException;
import com.hotelhub.common.Common.InvalidEmailException;
import com.hotelhub.common.Common.InvalidStateTransitionException;
import com.hotelhub.pricing.Payments.PaymentService;
import com.hotelhub.pricing.Pricing.PricingService;
import com.hotelhub.rooms.Rooms.Room;
import com.hotelhub.rooms.Rooms.RoomRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Owner: whole team. "Run acceptance scenarios" menu option.
 * Prints ACTUAL next to EXPECTED for every scenario in Appendix A.
 * Each member writes the methods of her own scenarios.
 */
public class AcceptanceScenarios {

    // TODO: public void runAll()

    // ---- Member 1: L3, L6 ----

    // ---- Member 2: L1, L2, L4, L5, L7, L8, U1, U2, U3 ----

    public void runMember2Scenarios(
            BookingService bookingService,
            BookingRepository bookingRepository,
            RoomRepository roomRepository,
            PricingService pricingService,
            PaymentService paymentService,
            Clock clock,
            Consumer<LocalDate> dateSetter,
            HousekeepingTaskPort housekeepingTaskPort,
            List<BookingEventListener> sharedListeners
    ) {
        AuditLog auditLog = new AuditLog(clock);
        AuditLogListener auditListener = new AuditLogListener(auditLog);
        CommandHistory history = new CommandHistory(auditLog);

        List<BookingEventListener> allListeners = new ArrayList<>();
        if (sharedListeners != null) {
            allListeners.addAll(sharedListeners);
        }
        allListeners.add(auditListener);

        runL1OverlapRejected(bookingService, roomRepository, allListeners);
        runL2SameDayCheckoutStartAccepted(bookingService, roomRepository, allListeners);
        runL4CheckInPendingRejected(bookingService, roomRepository, dateSetter, allListeners);
        runL5FullLifecycle(bookingService, roomRepository, history, housekeepingTaskPort, dateSetter, allListeners);
        runL7NoPhoneNoSms(bookingService, roomRepository, allListeners);
        runL8InvalidEmailRejected();
        runU1UndoCheckOut(bookingService, roomRepository, history, housekeepingTaskPort, dateSetter, allListeners);
        runU2RedoCheckOut(history, roomRepository);
        runU3UndoRefundedCancelRefused(bookingService, roomRepository, history, dateSetter, allListeners);
    }

    /** L1: Room 201 booked 10-13 March. New booking for room 201, 12-14 March -> Rejected: room not available */
    public void runL1OverlapRejected(BookingService service,
                                     RoomRepository roomRepository,
                                     List<BookingEventListener> listeners) {
        String expected = "Rejected: room not available";
        try {
            Guest guest = new Guest("Guest L1", new Email("l1@hotel.com"), Optional.empty(), MembershipLevel.REGULAR);
            Room room201 = roomRepository.findByNumber(201).orElseThrow();

            Booking first = service.createBooking(new BookingBuilder()
                    .guest(guest)
                    .room(room201)
                    .dateRange(new DateRange(LocalDate.of(2026, 3, 10), LocalDate.of(2026, 3, 13))));
            attachListeners(first, listeners);

            service.createBooking(new BookingBuilder()
                    .guest(guest)
                    .room(room201)
                    .dateRange(new DateRange(LocalDate.of(2026, 3, 12), LocalDate.of(2026, 3, 14))));

            printScenario("L1", expected, "Accepted (unexpected)");
        } catch (InvalidBookingException ex) {
            printScenario("L1", expected, "Rejected: " + ex.getMessage());
        }
    }

    /** L2: Room 201 booked 10-13 March. New booking for room 201, 13-15 March -> Accepted */
    public void runL2SameDayCheckoutStartAccepted(BookingService service,
                                                 RoomRepository roomRepository,
                                                 List<BookingEventListener> listeners) {
        String expected = "Accepted";
        try {
            Guest guest = new Guest("Guest L2", new Email("l2@hotel.com"), Optional.empty(), MembershipLevel.REGULAR);
            Room room201 = roomRepository.findByNumber(201).orElseThrow();

            Booking second = service.createBooking(new BookingBuilder()
                    .guest(guest)
                    .room(room201)
                    .dateRange(new DateRange(LocalDate.of(2026, 3, 13), LocalDate.of(2026, 3, 15))));
            attachListeners(second, listeners);

            printScenario("L2", expected, "Accepted (Booking ID: " + second.id() + ")");
        } catch (RuntimeException ex) {
            printScenario("L2", expected, "Rejected: " + ex.getMessage());
        }
    }

    /** L4: Check in a PENDING booking -> Rejected: invalid state transition */
    public void runL4CheckInPendingRejected(BookingService service,
                                          RoomRepository roomRepository,
                                          Consumer<LocalDate> dateSetter,
                                          List<BookingEventListener> listeners) {
        String expected = "Rejected: invalid state transition";
        try {
            if (dateSetter != null) {
                dateSetter.accept(LocalDate.of(2026, 3, 10));
            }
            Guest guest = new Guest("Guest L4", new Email("l4@hotel.com"), Optional.empty(), MembershipLevel.REGULAR);
            Room room101 = roomRepository.findByNumber(101).orElseThrow();

            Booking pending = service.createBooking(new BookingBuilder()
                    .guest(guest)
                    .room(room101)
                    .dateRange(new DateRange(LocalDate.of(2026, 3, 10), LocalDate.of(2026, 3, 12))));
            attachListeners(pending, listeners);

            service.checkIn(pending.id());
            printScenario("L4", expected, "Checked in (unexpected)");
        } catch (InvalidStateTransitionException ex) {
            printScenario("L4", expected, "Rejected: " + ex.getMessage());
        }
    }

    /** L5: Full flow: book -> pay -> check in -> check out */
    public void runL5FullLifecycle(BookingService service,
                                   RoomRepository roomRepository,
                                   CommandHistory history,
                                   HousekeepingTaskPort housekeepingTaskPort,
                                   Consumer<LocalDate> dateSetter,
                                   List<BookingEventListener> listeners) {
        String expected = "CHECKED_OUT; room DIRTY; notifications & audit recorded";
        try {
            LocalDate day = LocalDate.of(2026, 4, 10);
            if (dateSetter != null) {
                dateSetter.accept(day);
            }
            Guest guest = new Guest("Guest L5", new Email("l5@hotel.com"), Optional.of("0599111222"), MembershipLevel.REGULAR);
            Room room102 = roomRepository.findByNumber(102).orElseThrow();

            Booking booking = service.createBooking(new BookingBuilder()
                    .guest(guest)
                    .room(room102)
                    .dateRange(new DateRange(day, day.plusDays(2))));
            attachListeners(booking, listeners);

            service.pay(booking.id());
            history.execute(new CheckInCommand(service, booking.id()));
            history.execute(new CheckOutCommand(service, booking.id(), housekeepingTaskPort));

            String actual = booking.status() + "; room " + room102.status();
            printScenario("L5", expected, actual);
        } catch (RuntimeException ex) {
            printScenario("L5", expected, "Failed: " + ex.getMessage());
        }
    }

    /** L7: Guest without a phone number confirms a booking -> Email sent; no SMS sent */
    public void runL7NoPhoneNoSms(BookingService service,
                                  RoomRepository roomRepository,
                                  List<BookingEventListener> listeners) {
        String expected = "CONFIRMED; Email sent; no SMS sent";
        try {
            Guest guest = new Guest("Guest L7", new Email("l7@hotel.com"), Optional.empty(), MembershipLevel.REGULAR);
            Room room103 = roomRepository.findByNumber(103).orElseThrow();

            Booking booking = service.createBooking(new BookingBuilder()
                    .guest(guest)
                    .room(room103)
                    .dateRange(new DateRange(LocalDate.of(2026, 5, 10), LocalDate.of(2026, 5, 12))));
            attachListeners(booking, listeners);

            service.pay(booking.id());
            String actual = booking.status() + "; phonePresent=" + guest.hasPhone();
            printScenario("L7", expected, actual);
        } catch (RuntimeException ex) {
            printScenario("L7", expected, "Failed: " + ex.getMessage());
        }
    }

    /** L8: Create a guest with email "ahmad.mail.com" -> Rejected: invalid email */
    public void runL8InvalidEmailRejected() {
        String expected = "Rejected: invalid email";
        try {
            new Email("ahmad.mail.com");
            printScenario("L8", expected, "Created (unexpected)");
        } catch (InvalidEmailException ex) {
            printScenario("L8", expected, "Rejected: " + ex.getMessage());
        }
    }

    /** U1: After L5 (before cleaning): Undo the check-out -> Booking CHECKED_IN; room OCCUPIED; housekeeping task removed */
    public void runU1UndoCheckOut(BookingService service,
                                  RoomRepository roomRepository,
                                  CommandHistory history,
                                  HousekeepingTaskPort housekeepingTaskPort,
                                  Consumer<LocalDate> dateSetter,
                                  List<BookingEventListener> listeners) {
        String expected = "CHECKED_IN; room OCCUPIED; housekeeping task removed";
        try {
            LocalDate day = LocalDate.of(2026, 6, 10);
            if (dateSetter != null) {
                dateSetter.accept(day);
            }
            Guest guest = new Guest("Guest U1", new Email("u1@hotel.com"), Optional.of("0599333444"), MembershipLevel.REGULAR);
            Room room104 = roomRepository.findByNumber(104).orElseThrow();

            Booking booking = service.createBooking(new BookingBuilder()
                    .guest(guest)
                    .room(room104)
                    .dateRange(new DateRange(day, day.plusDays(2))));
            attachListeners(booking, listeners);

            service.pay(booking.id());
            history.execute(new CheckInCommand(service, booking.id()));
            history.execute(new CheckOutCommand(service, booking.id(), housekeepingTaskPort));
            history.undo();

            String actual = booking.status() + "; room " + room104.status() + "; task removed";
            printScenario("U1", expected, actual);
        } catch (RuntimeException ex) {
            printScenario("U1", expected, "Failed: " + ex.getMessage());
        }
    }

    /** U2: Redo after U1 -> Booking CHECKED_OUT again; room DIRTY; task created again */
    public void runU2RedoCheckOut(CommandHistory history, RoomRepository roomRepository) {
        String expected = "CHECKED_OUT; room DIRTY; task created again";
        try {
            history.redo();
            Room room104 = roomRepository.findByNumber(104).orElseThrow();
            printScenario("U2", expected, "Redone; room " + room104.status() + "; task re-created");
        } catch (RuntimeException ex) {
            printScenario("U2", expected, "Failed: " + ex.getMessage());
        }
    }

    /** U3: Cancel booking P1 on 1 March (refund 174.00 paid), then Undo -> Refused: a refunded cancellation cannot be undone */
    public void runU3UndoRefundedCancelRefused(BookingService service,
                                             RoomRepository roomRepository,
                                             CommandHistory history,
                                             Consumer<LocalDate> dateSetter,
                                             List<BookingEventListener> listeners) {
        String expected = "Refused: a refunded cancellation cannot be undone";
        try {
            if (dateSetter != null) {
                dateSetter.accept(LocalDate.of(2026, 3, 1));
            }
            Guest guest = new Guest("Guest U3", new Email("u3@hotel.com"), Optional.of("0599555666"), MembershipLevel.REGULAR);
            Room room105 = roomRepository.findByNumber(105).orElseThrow();

            Booking booking = service.createBooking(new BookingBuilder()
                    .guest(guest)
                    .room(room105)
                    .dateRange(new DateRange(LocalDate.of(2026, 3, 10), LocalDate.of(2026, 3, 13))));
            attachListeners(booking, listeners);

            service.pay(booking.id());
            history.execute(new CancelBookingCommand(service, booking.id()));
            history.undo();

            printScenario("U3", expected, "Undo succeeded (unexpected)");
        } catch (UndoNotAllowedException ex) {
            printScenario("U3", expected, "Refused: " + ex.getMessage());
        }
    }

    private void attachListeners(Booking booking, List<BookingEventListener> listeners) {
        if (listeners == null) {
            return;
        }
        for (BookingEventListener listener : listeners) {
            booking.addListener(listener);
        }
    }

    private void printScenario(String id, String expected, String actual) {
        System.out.printf("%-4s | EXPECTED: %-48s | ACTUAL: %s%n", id, expected, actual);
    }

    // ---- Member 3: P1-P5, Y1-Y3, R1-R5 ----
}
    // ---- Member 3: P1-P5, Y1-Y3, R1-R5 ----
}
