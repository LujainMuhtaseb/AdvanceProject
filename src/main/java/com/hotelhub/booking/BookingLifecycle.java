package com.hotelhub.booking;

import com.hotelhub.common.Common.BookingEventListener;

/**
 * Owner: Member 2 - COMMAND (undo/redo), audit log, console menus.
 * Use with:  import com.hotelhub.booking.BookingLifecycle.*;
 */
public final class BookingLifecycle {
    private BookingLifecycle() { }

    // ===================== COMMAND =====================

    /** COMMAND: execute(), undo(), description(). */
    public interface Command {
    }

    /** undo: remove the booking. */
    public static class CreateBookingCommand implements Command {
    }

    /** undo: back to CONFIRMED, room AVAILABLE. */
    public static class CheckInCommand implements Command {
    }

    /** undo: back to CHECKED_IN, room OCCUPIED, housekeeping task removed (U1). */
    public static class CheckOutCommand implements Command {
    }

    /** undo refused with UndoNotAllowedException if the refund was already paid (U3). */
    public static class CancelBookingCommand implements Command {
    }

    /** INVOKER: undo/redo stacks (multi-level). Records execute/undo/redo in AuditLog. */
    public static class CommandHistory {
    }

    // ===================== AUDIT =====================

    /** record(String) with time from the injected Clock; entries() unmodifiable. */
    public static class AuditLog {
    }

    /** OBSERVER: writes every booking event to the AuditLog. */
    public static class AuditLogListener implements BookingEventListener {
    }

    // ===================== CONSOLE =====================

    /** Main menu: Receptionist / Housekeeping / Manager / Run acceptance scenarios. */
    public static class ConsoleMenu {
    }

    /** Register guest, create booking, pay, check in, check out, cancel, no-show, Undo, Redo. */
    public static class ReceptionistMenu {
    }
}
