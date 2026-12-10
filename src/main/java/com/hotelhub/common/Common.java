package com.hotelhub.common;

/**
 * Owner: whole team. Shared types that every part uses.
 * Use them with:  import com.hotelhub.common.Common.*;
 */
public final class Common {
    private Common() { }

    // ===================== OBSERVER (shared contract) =====================

    /** OBSERVER: every listener implements this. Booking only knows this interface. */
    public interface BookingEventListener {
        // TODO: void onEvent(BookingEventType type, Booking booking);
    }

    public enum BookingEventType {
        CREATED, CONFIRMED, CHECKED_IN, CHECKED_OUT, CANCELLED, NO_SHOW
    }

    // ===================== EXCEPTIONS =====================

    /** Base unchecked exception of the domain. */
    public static class HotelHubException extends RuntimeException {
        public HotelHubException(String message) { super(message); }
    }

    /** Member 1/2: overlapping booking, room in MAINTENANCE (L3), or DIRTY room at check-in. */
    public static class RoomNotAvailableException extends HotelHubException {
        public RoomNotAvailableException(String message) { super(message); }
    }

    /** Room or booking not found. */
    public static class NotFoundException extends HotelHubException {
        public NotFoundException(String message) { super(message); }
    }

    /** Member 2: action not allowed in the current booking state (L4). */
    public static class InvalidStateTransitionException extends HotelHubException {
        public InvalidStateTransitionException(String message) { super(message); }
    }

    /** Member 2: invalid email (L8). */
    public static class InvalidEmailException extends HotelHubException {
        public InvalidEmailException(String message) { super(message); }
    }

    /** Member 2: builder validation - missing fields, check-out not after check-in. */
    public static class InvalidBookingException extends HotelHubException {
        public InvalidBookingException(String message) { super(message); }
    }

    /** Member 2: undo refused, e.g. refunded cancellation (U3). */
    public static class UndoNotAllowedException extends HotelHubException {
        public UndoNotAllowedException(String message) { super(message); }
    }

    /** Member 3: payment or refund declined (Y2). Our own message, never SDK codes. */
    public static class PaymentDeclinedException extends HotelHubException {
        public PaymentDeclinedException(String message) { super(message); }
    }
}
