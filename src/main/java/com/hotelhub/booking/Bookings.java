package com.hotelhub.booking;

/**
 * Owner: Member 2 - Guests, bookings, BUILDER, STATE, repository, service.
 * Use with:  import com.hotelhub.booking.Bookings.*;
 */
public final class Bookings {
    private Bookings() { }

    // ===================== VALUE OBJECTS =====================

    /** Immutable. Validates in the constructor, throws InvalidEmailException. */
    public static final class Email {
    }

    /** Immutable. checkIn, checkOut, nights(), overlaps(other). Same-day turnover allowed. */
    public static final class DateRange {
    }

    // ===================== GUEST =====================

    /** Carries its discount factor (1.00 / 0.95 / 0.90) and refund policy - no if/switch on it. */
    public enum MembershipLevel { REGULAR, SILVER, GOLD }

    /** name, Email, Optional phone, MembershipLevel. hasPhone(). */
    public static class Guest {
    }

    // ===================== BOOKING + BUILDER =====================

    /** Label only (display, reports). Behaviour lives in the State classes. */
    public enum BookingStatus { PENDING, CONFIRMED, CHECKED_IN, CHECKED_OUT, CANCELLED, NO_SHOW }

    /**
     * id, Guest, Room, DateRange, extras (extraBed, airportPickup, lateCheckout,
     * specialRequests), total (fixed at creation), Payment, current BookingState.
     * Keeps List<BookingEventListener> and notifies them on every change
     * (OBSERVER subject) - never knows the concrete listeners.
     * pay/checkIn/checkOut/cancel/markNoShow are delegated to the state.
     */
    public static class Booking {
    }

    /** BUILDER: fluent setters for required fields and optional extras. build() validates. */
    public static class BookingBuilder {
    }

    // ===================== STATE =====================

    /**
     * STATE: pay(), checkIn(), checkOut(), cancel(), markNoShow(), status().
     * Not allowed -> InvalidStateTransitionException.
     */
    public interface BookingState {
    }

    /** pay -> CONFIRMED, cancel -> CANCELLED (no refund). */
    public static class PendingState implements BookingState {
    }

    /** checkIn (on check-in date), cancel (refund rules), markNoShow (on/after check-in date). */
    public static class ConfirmedState implements BookingState {
    }

    /** checkOut -> CHECKED_OUT. */
    public static class CheckedInState implements BookingState {
    }

    public static class CheckedOutState implements BookingState {
    }

    public static class CancelledState implements BookingState {
    }

    public static class NoShowState implements BookingState {
    }

    // ===================== REPOSITORY + SERVICE =====================

    /** save, findById, findByRoom, findAll, remove (undo of create). */
    public interface BookingRepository {
    }

    public static class InMemoryBookingRepository implements BookingRepository {
    }

    /**
     * registerGuest, createBooking (overlap + maintenance check), pay, checkIn,
     * checkOut, cancel, markNoShow. Everything injected (repos, PricingService,
     * PaymentService, listeners, Clock).
     */
    public static class BookingService {
    }
}
