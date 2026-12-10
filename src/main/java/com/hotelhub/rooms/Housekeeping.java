package com.hotelhub.rooms;

import com.hotelhub.common.Common.BookingEventListener;

/**
 * Owner: Member 1 - Housekeeping + monthly report.
 * Use with:  import com.hotelhub.rooms.Housekeeping.*;
 */
public final class Housekeeping {
    private Housekeeping() { }

    /** room, createdAt, completed. complete(). */
    public static class HousekeepingTask {
    }

    /**
     * Keeps the task list. createTask(room), removeTask(room) (undo of check-out),
     * listTasks(), markCleaned(room) -> room AVAILABLE, task completed.
     */
    public static class HousekeepingService {
    }

    /** OBSERVER: on CHECKED_OUT -> room DIRTY + HousekeepingService.createTask. */
    public static class HousekeepingListener implements BookingEventListener {
    }

    /** Console: list tasks, mark room cleaned. */
    public static class HousekeepingMenu {
    }

    /**
     * monthlyReport(YearMonth): occupancy = booked room-nights / (rooms x days in month)
     * + revenue (method written by Member 3). Prints to console and writes a .txt file.
     */
    public static class ReportService {
    }
}
