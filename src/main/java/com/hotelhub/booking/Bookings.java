
package com.hotelhub.booking;

import com.hotelhub.common.Common;
import com.hotelhub.common.Common.BookingEventListener;
import com.hotelhub.common.Common.BookingEventType;
import com.hotelhub.common.Common.InvalidBookingException;
import com.hotelhub.common.Common.InvalidStateTransitionException;
import com.hotelhub.common.Common.NotFoundException;
import com.hotelhub.common.Common.RoomNotAvailableException;

import com.hotelhub.rooms.Rooms.Room;
import com.hotelhub.rooms.Rooms.RoomRepository;
import com.hotelhub.rooms.Rooms.RoomStatus;

import com.hotelhub.pricing.Pricing.Money;
import com.hotelhub.pricing.Pricing.PricingService;
import com.hotelhub.pricing.Payments.Payment;
import com.hotelhub.pricing.Payments.PaymentService;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class Bookings {

    private Bookings() {
    }

    // =====================================================
    // EMAIL VALUE OBJECT
    // =====================================================

    public static final class Email {

        private final String value;

        public Email(String value) {

            if (value == null) {
                throw new Common.InvalidEmailException(
                        "Email cannot be null"
                );
            }

            String normalized = value.trim().toLowerCase();

            if (!normalized.matches(
                    "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {

                throw new Common.InvalidEmailException(
                        "Invalid email address"
                );
            }

            this.value = normalized;
        }

        public String value() {
            return value;
        }

        @Override
        public String toString() {
            return value;
        }

        @Override
        public boolean equals(Object obj) {

            if (this == obj) {
                return true;
            }

            if (obj == null || obj.getClass() != getClass()) {
                return false;
            }

            Email other = (Email) obj;

            return value.equals(other.value);
        }

        @Override
        public int hashCode() {
            return Objects.hash(value);
        }
    }

    // =====================================================
    // DATE RANGE VALUE OBJECT
    // =====================================================

    public static final class DateRange {

        private final LocalDate checkIn;
        private final LocalDate checkOut;

        public DateRange(
                LocalDate checkIn,
                LocalDate checkOut) {

            if (checkIn == null || checkOut == null ||
                    !checkOut.isAfter(checkIn)) {

                throw new InvalidBookingException(
                        "Invalid booking dates"
                );
            }

            this.checkIn = checkIn;
            this.checkOut = checkOut;
        }

        public LocalDate checkIn() {
            return checkIn;
        }

        public LocalDate checkOut() {
            return checkOut;
        }

        public long nights() {
            return ChronoUnit.DAYS.between(
                    checkIn,
                    checkOut
            );
        }

        /*
         * Two bookings overlap when:
         *
         * First check-in < second checkout
         * AND
         * First checkout > second check-in
         *
         * Therefore same-day checkout/check-in is allowed.
         */

        public boolean overlaps(DateRange other) {

            Objects.requireNonNull(other);

            return checkIn.isBefore(other.checkOut)
                    && checkOut.isAfter(other.checkIn);
        }

        @Override
        public boolean equals(Object obj) {

            if (this == obj) {
                return true;
            }

            if (obj == null || obj.getClass() != getClass()) {
                return false;
            }

            DateRange other = (DateRange) obj;

            return checkIn.equals(other.checkIn)
                    && checkOut.equals(other.checkOut);
        }

        @Override
        public int hashCode() {
            return Objects.hash(checkIn, checkOut);
        }

        @Override
        public String toString() {
            return checkIn + " to " + checkOut;
        }
    }

    // =====================================================
    // MEMBERSHIP
    // =====================================================

    public enum MembershipLevel {

        REGULAR(1.00),
        SILVER(0.95),
        GOLD(0.90);

        private final double discountFactor;

        MembershipLevel(double discountFactor) {
            this.discountFactor = discountFactor;
        }

        public double discountFactor() {
            return discountFactor;
        }
    }

    // =====================================================
    // GUEST
    // =====================================================

    public static final class Guest {

        private final String name;
        private final Email email;
        private final Optional<String> phone;
        private final MembershipLevel membershipLevel;

        public Guest(
                String name,
                Email email,
                Optional<String> phone,
                MembershipLevel membershipLevel) {

            if (name == null || name.isBlank()) {
                throw new InvalidBookingException(
                        "Guest name cannot be empty"
                );
            }

            this.name = name.trim();

            this.email = Objects.requireNonNull(email);

            this.phone = phone == null
                    ? Optional.empty()
                    : phone.map(String::trim)
                           .filter(value -> !value.isEmpty());

            this.membershipLevel =
                    Objects.requireNonNull(membershipLevel);
        }

        public String name() {
            return name;
        }

        public Email email() {
            return email;
        }

        public Optional<String> phone() {
            return phone;
        }

        public MembershipLevel membershipLevel() {
            return membershipLevel;
        }

        public boolean hasPhone() {
            return phone.isPresent();
        }
    }

    // =====================================================
    // BOOKING STATUS
    // =====================================================

    public enum BookingStatus {

        PENDING,
        CONFIRMED,
        CHECKED_IN,
        CHECKED_OUT,
        CANCELLED,
        NO_SHOW
    }

    // =====================================================
    // BOOKING STATE INTERFACE
    // =====================================================

    public interface BookingState {

        void pay(Booking booking);

        void checkIn(Booking booking);

        void checkOut(Booking booking);

        void cancel(Booking booking);

        void markNoShow(Booking booking);

        BookingStatus status();
    }

    // =====================================================
    // BOOKING
    // =====================================================

    public static class Booking {

        private final String id;

        private final Guest guest;
        private final Room room;
        private final DateRange dateRange;

        private final boolean extraBed;
        private final boolean airportPickup;
        private final boolean lateCheckout;

        private final String specialRequests;

        private final Money total;

        private Payment payment;

        private BookingState state;

        private final List<BookingEventListener> listeners =
                new ArrayList<>();

        private boolean refundPaid;

        private Booking(
                Guest guest,
                Room room,
                DateRange dateRange,
                boolean extraBed,
                boolean airportPickup,
                boolean lateCheckout,
                String specialRequests,
                Money total) {

            this.id = UUID.randomUUID().toString();

            this.guest = Objects.requireNonNull(guest);
            this.room = Objects.requireNonNull(room);
            this.dateRange = Objects.requireNonNull(dateRange);

            this.extraBed = extraBed;
            this.airportPickup = airportPickup;
            this.lateCheckout = lateCheckout;

            this.specialRequests = specialRequests == null
                    ? ""
                    : specialRequests.trim();

            this.total = Objects.requireNonNull(total);

            this.state = new PendingState();
        }

        // ---------------- GETTERS ----------------

        public String id() {
            return id;
        }

        public Guest guest() {
            return guest;
        }

        public Room room() {
            return room;
        }

        public DateRange dateRange() {
            return dateRange;
        }

        public boolean extraBed() {
            return extraBed;
        }

        public boolean airportPickup() {
            return airportPickup;
        }

        public boolean lateCheckout() {
            return lateCheckout;
        }

        public String specialRequests() {
            return specialRequests;
        }

        public Money total() {
            return total;
        }

        public Optional<Payment> payment() {
            return Optional.ofNullable(payment);
        }

        public BookingStatus status() {
            return state.status();
        }

        public boolean isRefundPaid() {
            return refundPaid;
        }

        // ---------------- LISTENERS ----------------

        public void addListener(BookingEventListener listener) {

            if (listener != null &&
                    !listeners.contains(listener)) {

                listeners.add(listener);
            }
        }

        public void removeListener(BookingEventListener listener) {
            listeners.remove(listener);
        }

        private void notifyListeners(BookingEventType type) {

            for (BookingEventListener listener :
                    new ArrayList<>(listeners)) {

                listener.onEvent(type, this);
            }
        }

        /*
         * Publish CREATED after listeners are attached
         * and the booking is saved.
         */
        private void publishCreated() {
            notifyListeners(BookingEventType.CREATED);
        }

        // ---------------- STATE MANAGEMENT ----------------

        private void changeState(
                BookingState newState,
                BookingEventType eventType) {

            this.state = Objects.requireNonNull(newState);

            notifyListeners(eventType);
        }

        public void setPayment(Payment payment) {
            this.payment = Objects.requireNonNull(payment);
        }

        public void pay() {
            state.pay(this);
        }

        public void checkIn() {
            state.checkIn(this);
        }

        public void checkOut() {
            state.checkOut(this);
        }

        public void cancel() {
            state.cancel(this);
        }

        public void markNoShow() {
            state.markNoShow(this);
        }

        // ---------------- UNDO OPERATIONS ----------------

        public void undoCheckIn() {

            if (status() != BookingStatus.CHECKED_IN) {
                throw new InvalidStateTransitionException(
                        "Cannot undo check-in"
                );
            }

            room.makeAvailable();

            changeState(
                    new ConfirmedState(),
                    BookingEventType.CONFIRMED
            );
        }

        public void undoCheckOut() {

            if (status() != BookingStatus.CHECKED_OUT) {
                throw new InvalidStateTransitionException(
                        "Cannot undo check-out"
                );
            }

            room.restoreOccupiedFromDirty();

            changeState(
                    new CheckedInState(),
                    BookingEventType.CHECKED_IN
            );
        }

        public void restorePendingAfterUndoCancellation() {

            if (status() != BookingStatus.CANCELLED) {
                throw new InvalidStateTransitionException(
                        "Cannot restore pending booking"
                );
            }

            if (refundPaid) {
                throw new Common.UndoNotAllowedException(
                        "Cannot undo cancellation after refund"
                );
            }

            changeState(
                    new PendingState(),
                    BookingEventType.CREATED
            );
        }

        public void restoreConfirmedAfterUndoCancellation() {

            if (status() != BookingStatus.CANCELLED) {
                throw new InvalidStateTransitionException(
                        "Cannot restore confirmed booking"
                );
            }

            if (refundPaid) {
                throw new Common.UndoNotAllowedException(
                        "Cannot undo cancellation after refund"
                );
            }

            changeState(
                    new ConfirmedState(),
                    BookingEventType.CONFIRMED
            );
        }

        public void markRefundPaid() {
            refundPaid = true;
        }

        // ---------------- INTERNAL STATE HELPERS ----------------

        private void confirm() {

            changeState(
                    new ConfirmedState(),
                    BookingEventType.CONFIRMED
            );
        }

        private void finishCheckIn() {

            room.occupy();

            changeState(
                    new CheckedInState(),
                    BookingEventType.CHECKED_IN
            );
        }

        private void finishCheckOut() {

            room.markDirty();

            changeState(
                    new CheckedOutState(),
                    BookingEventType.CHECKED_OUT
            );
        }

        private void finishCancellation() {

            changeState(
                    new CancelledState(),
                    BookingEventType.CANCELLED
            );
        }

        private void finishNoShow() {

            changeState(
                    new NoShowState(),
                    BookingEventType.NO_SHOW
            );
        }
    }

    // =====================================================
    // PENDING STATE
    // =====================================================

    public static class PendingState implements BookingState {

        @Override
        public void pay(Booking booking) {
            booking.confirm();
        }

        @Override
        public void checkIn(Booking booking) {
            invalid("Cannot check in a pending booking");
        }

        @Override
        public void checkOut(Booking booking) {
            invalid("Cannot check out a pending booking");
        }

        @Override
        public void cancel(Booking booking) {
            booking.finishCancellation();
        }

        @Override
        public void markNoShow(Booking booking) {
            invalid("Pending booking cannot be marked as no-show");
        }

        @Override
        public BookingStatus status() {
            return BookingStatus.PENDING;
        }
    }

    // =====================================================
    // CONFIRMED STATE
    // =====================================================

    public static class ConfirmedState implements BookingState {

        @Override
        public void pay(Booking booking) {
            invalid("Booking is already confirmed");
        }

        @Override
        public void checkIn(Booking booking) {
            booking.finishCheckIn();
        }

        @Override
        public void checkOut(Booking booking) {
            invalid("Guest must check in first");
        }

        @Override
        public void cancel(Booking booking) {
            booking.finishCancellation();
        }

        @Override
        public void markNoShow(Booking booking) {
            booking.finishNoShow();
        }

        @Override
        public BookingStatus status() {
            return BookingStatus.CONFIRMED;
        }
    }

    // =====================================================
    // CHECKED IN STATE
    // =====================================================

    public static class CheckedInState implements BookingState {

        @Override
        public void pay(Booking booking) {
            invalid("Booking is already paid");
        }

        @Override
        public void checkIn(Booking booking) {
            invalid("Guest is already checked in");
        }

        @Override
        public void checkOut(Booking booking) {
            booking.finishCheckOut();
        }

        @Override
        public void cancel(Booking booking) {
            invalid("Cannot cancel after check-in");
        }

        @Override
        public void markNoShow(Booking booking) {
            invalid("Cannot mark checked-in booking as no-show");
        }

        @Override
        public BookingStatus status() {
            return BookingStatus.CHECKED_IN;
        }
    }

    // =====================================================
    // CHECKED OUT STATE
    // =====================================================

    public static class CheckedOutState implements BookingState {

        @Override
        public void pay(Booking booking) {
            invalid("Booking is already completed");
        }

        @Override
        public void checkIn(Booking booking) {
            invalid("Booking is already completed");
        }

        @Override
        public void checkOut(Booking booking) {
            invalid("Booking is already checked out");
        }

        @Override
        public void cancel(Booking booking) {
            invalid("Cannot cancel a completed booking");
        }

        @Override
        public void markNoShow(Booking booking) {
            invalid("Completed booking cannot be no-show");
        }

        @Override
        public BookingStatus status() {
            return BookingStatus.CHECKED_OUT;
        }
    }

    // =====================================================
    // CANCELLED STATE
    // =====================================================

    public static class CancelledState implements BookingState {

        @Override
        public void pay(Booking booking) {
            invalid("Cancelled booking cannot be paid");
        }

        @Override
        public void checkIn(Booking booking) {
            invalid("Cancelled booking cannot check in");
        }

        @Override
        public void checkOut(Booking booking) {
            invalid("Cancelled booking cannot check out");
        }

        @Override
        public void cancel(Booking booking) {
            invalid("Booking is already cancelled");
        }

        @Override
        public void markNoShow(Booking booking) {
            invalid("Cancelled booking cannot be no-show");
        }

        @Override
        public BookingStatus status() {
            return BookingStatus.CANCELLED;
        }
    }

    // =====================================================
    // NO SHOW STATE
    // =====================================================

    public static class NoShowState implements BookingState {

        @Override
        public void pay(Booking booking) {
            invalid("No-show booking cannot be paid");
        }

        @Override
        public void checkIn(Booking booking) {
            invalid("No-show booking cannot check in");
        }

        @Override
        public void checkOut(Booking booking) {
            invalid("No-show booking cannot check out");
        }

        @Override
        public void cancel(Booking booking) {
            invalid("No-show booking cannot be cancelled");
        }

        @Override
        public void markNoShow(Booking booking) {
            invalid("Booking is already no-show");
        }

        @Override
        public BookingStatus status() {
            return BookingStatus.NO_SHOW;
        }
    }

    // =====================================================
    // STATE ERROR HELPER
    // =====================================================

    private static void invalid(String message) {

        throw new InvalidStateTransitionException(message);
    }

    // =====================================================
    // BOOKING BUILDER
    // =====================================================

    public static class BookingBuilder {

        private Guest guest;
        private Room room;
        private DateRange dateRange;

        private boolean extraBed;
        private boolean airportPickup;
        private boolean lateCheckout;

        private String specialRequests = "";

        public BookingBuilder guest(Guest guest) {
            this.guest = guest;
            return this;
        }

        public BookingBuilder room(Room room) {
            this.room = room;
            return this;
        }

        public BookingBuilder dateRange(DateRange dateRange) {
            this.dateRange = dateRange;
            return this;
        }

        public BookingBuilder dates(
                LocalDate checkIn,
                LocalDate checkOut) {

            this.dateRange = new DateRange(
                    checkIn,
                    checkOut
            );

            return this;
        }

        public BookingBuilder extraBed(boolean value) {
            this.extraBed = value;
            return this;
        }

        public BookingBuilder airportPickup(boolean value) {
            this.airportPickup = value;
            return this;
        }

        public BookingBuilder lateCheckout(boolean value) {
            this.lateCheckout = value;
            return this;
        }

        public BookingBuilder specialRequests(String requests) {
            this.specialRequests = requests;
            return this;
        }

        public Booking build(PricingService pricingService) {

            Objects.requireNonNull(pricingService);

            if (guest == null ||
                    room == null ||
                    dateRange == null) {

                throw new InvalidBookingException(
                        "Guest, room and dates are required"
                );
            }

            Money total = pricingService.calculateTotal(
                    room,
                    (int) dateRange.nights(),
                    extraBed,
                    airportPickup,
                    lateCheckout,
                    guest.membershipLevel().discountFactor()
            );

            return new Booking(
                    guest,
                    room,
                    dateRange,
                    extraBed,
                    airportPickup,
                    lateCheckout,
                    specialRequests,
                    total
            );
        }
    }

    // =====================================================
    // BOOKING REPOSITORY
    // =====================================================

    public interface BookingRepository {

        void save(Booking booking);

        Optional<Booking> findById(String id);

        List<Booking> findByRoom(String roomNumber);

        List<Booking> findAll();

        void remove(String id);
    }

    // =====================================================
    // IN-MEMORY BOOKING REPOSITORY
    // =====================================================

    public static class InMemoryBookingRepository
            implements BookingRepository {

        private final Map<String, Booking> bookings =
                new LinkedHashMap<>();

        @Override
        public void save(Booking booking) {

            Objects.requireNonNull(booking);

            // Save also supports re-inserting a booking
            // after undo, using its original ID.

            bookings.put(booking.id(), booking);
        }

        @Override
        public Optional<Booking> findById(String id) {

            return Optional.ofNullable(
                    bookings.get(id)
            );
        }

        @Override
        public List<Booking> findByRoom(String roomNumber) {

            List<Booking> result = new ArrayList<>();

            for (Booking booking : bookings.values()) {

                if (booking.room()
                        .getNumber()
                        .equals(roomNumber)) {

                    result.add(booking);
                }
            }

            return Collections.unmodifiableList(result);
        }

        @Override
        public List<Booking> findAll() {

            return Collections.unmodifiableList(
                    new ArrayList<>(bookings.values())
            );
        }

        @Override
        public void remove(String id) {
            bookings.remove(id);
        }
    }

    // =====================================================
    // BOOKING SERVICE
    // =====================================================

    public static class BookingService {

        private final BookingRepository bookingRepository;
        private final RoomRepository roomRepository;

        private final PricingService pricingService;
        private final PaymentService paymentService;

        private final Clock clock;

        private final List<BookingEventListener> listeners =
                new ArrayList<>();

        public BookingService(
                BookingRepository bookingRepository,
                RoomRepository roomRepository,
                PricingService pricingService,
                PaymentService paymentService,
                Clock clock) {

            this.bookingRepository =
                    Objects.requireNonNull(bookingRepository);

            this.roomRepository =
                    Objects.requireNonNull(roomRepository);

            this.pricingService =
                    Objects.requireNonNull(pricingService);

            this.paymentService =
                    Objects.requireNonNull(paymentService);

            this.clock = Objects.requireNonNull(clock);
        }

        // ---------------- LISTENERS ----------------

        public void addListener(BookingEventListener listener) {

            if (listener != null &&
                    !listeners.contains(listener)) {

                listeners.add(listener);
            }
        }

        public void removeListener(BookingEventListener listener) {
            listeners.remove(listener);
        }

        private void attachListeners(Booking booking) {

            for (BookingEventListener listener : listeners) {
                booking.addListener(listener);
            }
        }

        // ---------------- GUEST REGISTRATION ----------------

        public Guest registerGuest(
                String name,
                String email,
                String phone,
                MembershipLevel membershipLevel) {

            Optional<String> optionalPhone =
                    Optional.ofNullable(phone)
                            .map(String::trim)
                            .filter(value -> !value.isEmpty());

            return new Guest(
                    name,
                    new Email(email),
                    optionalPhone,
                    membershipLevel
            );
        }

        // ---------------- CREATE BOOKING ----------------

        public Booking createBooking(BookingBuilder builder) {

            Objects.requireNonNull(builder);

            Booking booking = builder.build(pricingService);

            return createBooking(booking);
        }

        public Booking createBooking(Booking booking) {

            Objects.requireNonNull(booking);

            Room room = roomRepository
                    .findByNumber(booking.room().getNumber())
                    .orElseThrow(() ->
                            new NotFoundException(
                                    "Room not found: "
                                            + booking.room().getNumber()
                            )
                    );

            /*
             * Ensure the booking uses the exact room object
             * stored in RoomRepository.
             */
            if (room != booking.room()) {
                throw new InvalidBookingException(
                        "Booking must use the room instance from RoomRepository"
                );
            }

            if (room.getStatus() == RoomStatus.MAINTENANCE ||
                    room.getStatus() == RoomStatus.DIRTY) {

                throw new RoomNotAvailableException(
                        "Room is not available for booking"
                );
            }

            for (Booking existing :
                    bookingRepository.findByRoom(room.getNumber())) {

                if (existing.dateRange().overlaps(
                        booking.dateRange())) {

                    if (existing.status() != BookingStatus.CANCELLED &&
                            existing.status() != BookingStatus.NO_SHOW) {

                        throw new RoomNotAvailableException(
                                "Room already has an overlapping booking"
                        );
                    }
                }
            }

            attachListeners(booking);

            bookingRepository.save(booking);

            // Notify all listeners that a new booking was created.
            booking.publishCreated();

            return booking;
        }

        // ---------------- FIND BOOKING ----------------

        public Booking findBooking(String bookingId) {

            return bookingRepository
                    .findById(bookingId)
                    .orElseThrow(() ->
                            new NotFoundException(
                                    "Booking not found: " + bookingId
                            )
                    );
        }

        public List<Booking> getAllBookings() {
            return bookingRepository.findAll();
        }

        // ---------------- PAYMENT ----------------

        public void pay(String bookingId) {

            Booking booking = findBooking(bookingId);

            if (booking.status() != BookingStatus.PENDING) {
                throw new InvalidStateTransitionException(
                        "Only pending bookings can be paid"
                );
            }

            // PaymentService communicates with the active gateway.
            // It is expected to assign the Payment to the booking.

            paymentService.pay(booking);

            booking.pay();
        }

        // ---------------- CHECK IN ----------------

        public void checkIn(String bookingId) {

            Booking booking = findBooking(bookingId);

            LocalDate today = LocalDate.now(clock);

            if (!today.equals(booking.dateRange().checkIn())) {

                throw new InvalidBookingException(
                        "Check-in is allowed only on the check-in date"
                );
            }

            Room room = roomRepository
                    .findByNumber(booking.room().getNumber())
                    .orElseThrow(() ->
                            new NotFoundException("Room not found")
                    );

            if (!room.canCheckIn()) {

                throw new RoomNotAvailableException(
                        "Room is not ready for check-in"
                );
            }

            booking.checkIn();
        }

        // ---------------- CHECK OUT ----------------

        public void checkOut(String bookingId) {

            Booking booking = findBooking(bookingId);

            LocalDate today = LocalDate.now(clock);

            if (today.isBefore(booking.dateRange().checkIn()) ||
                    today.isAfter(booking.dateRange().checkOut())) {

                throw new InvalidBookingException(
                        "Check-out is outside the booking period"
                );
            }

            booking.checkOut();
        }

        // ---------------- CANCELLATION ----------------

        public void cancel(String bookingId) {

            Booking booking = findBooking(bookingId);

            if (booking.status() == BookingStatus.PENDING) {

                booking.cancel();
                return;
            }

            if (booking.status() == BookingStatus.CONFIRMED) {

                // Refund policy and amount are handled by PaymentService.
                paymentService.refund(booking);

                /*
                 * This flag currently indicates that the refund
                 * operation has been completed.
                 *
                 * It must be refined if PaymentService supports
                 * zero-value refunds.
                 */
                booking.markRefundPaid();

                booking.cancel();
                return;
            }

            throw new InvalidStateTransitionException(
                    "This booking cannot be cancelled"
            );
        }

        // ---------------- NO SHOW ----------------

        public void markNoShow(String bookingId) {

            Booking booking = findBooking(bookingId);

            LocalDate today = LocalDate.now(clock);

            if (today.isBefore(booking.dateRange().checkIn())) {

                throw new InvalidBookingException(
                        "No-show is allowed on or after check-in date"
                );
            }

            booking.markNoShow();
        }

        // ---------------- REPOSITORY ACCESS ----------------

        public BookingRepository repository() {
            return bookingRepository;
        }

        public RoomRepository roomRepository() {
            return roomRepository;
        }

        public Clock clock() {
            return clock;
        }
    }
}
