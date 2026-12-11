package com.hotelhub.common;
public final class Common {
    private Common() { }
    public interface BookingEventListener {
       void onEvent(BookingEventType type, com.hotelhub.booking.Bookings.Booking booking);
    }
    public enum BookingEventType {
        CREATED, CONFIRMED, CHECKED_IN, CHECKED_OUT, CANCELLED, NO_SHOW
    }
    public static class HotelHubException extends RuntimeException {
        public HotelHubException(String message) { super(message); }
    }
    public static class RoomNotAvailableException extends HotelHubException {
        public RoomNotAvailableException(String message) { super(message); }
    }
    public static class NotFoundException extends HotelHubException {
        public NotFoundException(String message) { super(message); }
    }
    public static class InvalidStateTransitionException extends HotelHubException {
        public InvalidStateTransitionException(String message) { super(message); }
    }
    public static class InvalidEmailException extends HotelHubException {
        public InvalidEmailException(String message) { super(message); }
    }
    public static class InvalidBookingException extends HotelHubException {
        public InvalidBookingException(String message) { super(message); }
    }
    public static class UndoNotAllowedException extends HotelHubException {
        public UndoNotAllowedException(String message) { super(message); }
    }
    public static class PaymentDeclinedException extends HotelHubException {
        public PaymentDeclinedException(String message) { super(message); }
    }
}