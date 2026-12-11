
package com.hotelhub.common;

import com.hotelhub.booking.Bookings.Booking;

/**
 * Owner: whole team.
 * Shared types that every part uses.
 *
 * Use with:
 * import com.hotelhub.common.Common.*;
 */
public final class Common {

    private Common() {
    }

    // ===================== OBSERVER =====================

    /**
     * OBSERVER:
     * Every listener implements this interface.
     * Booking only knows this shared interface.
     */
    public interface BookingEventListener {

        void onEvent(
                BookingEventType type,
                Booking booking
        );
    }

    public enum BookingEventType {
        CREATED,
        CONFIRMED,
        CHECKED_IN,
        CHECKED_OUT,
        CANCELLED,
        NO_SHOW
    }

    // ===================== EXCEPTIONS =====================

    /**
     * Base unchecked exception of the domain.
     */
    public static class HotelHubException
            extends RuntimeException {

        public HotelHubException(String message) {
            super(message);
        }
    }

    /**
     * Room unavailable, overlapping booking,
     * maintenance or dirty room.
     */
    public static class RoomNotAvailableException
            extends HotelHubException {

        public RoomNotAvailableException(String message) {
            super(message);
        }
    }

    /**
     * Room or booking not found.
     */
    public static class NotFoundException
            extends HotelHubException {

        public NotFoundException(String message) {
            super(message);
        }
    }

    /**
     * Action not allowed in current booking state.
     */
    public static class InvalidStateTransitionException
            extends HotelHubException {

        public InvalidStateTransitionException(String message) {
            super(message);
        }
    }

    /**
     * Invalid email.
     */
    public static class InvalidEmailException
            extends HotelHubException {

        public InvalidEmailException(String message) {
            super(message);
        }
    }

    /**
     * Builder validation:
     * Missing fields or invalid booking dates.
     */
    public static class InvalidBookingException
            extends HotelHubException {

        public InvalidBookingException(String message) {
            super(message);
        }
    }

    /**
     * Undo refused, for example refunded cancellation.
     */
    public static class UndoNotAllowedException
            extends HotelHubException {

        public UndoNotAllowedException(String message) {
            super(message);
        }
    }

    /**
     * Payment or refund declined.
     */
    public static class PaymentDeclinedException
            extends HotelHubException {

        public PaymentDeclinedException(String message) {
            super(message);
        }
    }
}
