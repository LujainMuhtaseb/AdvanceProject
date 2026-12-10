package com.hotelhub.rooms;

import com.hotelhub.common.Common.BookingEventListener;

/**
 * Owner: Member 1 - Housekeeping + monthly report.
 * Use with:  import com.hotelhub.rooms.Housekeeping.*;
 */
public final class Housekeeping {
    private Housekeeping() { }

    
/** Represents one room-cleaning task. */
public static class HousekeepingTask {

    private final Rooms.Room room;
    private final java.time.Instant createdAt;
    private boolean completed;

    public HousekeepingTask(Rooms.Room room, java.time.Instant createdAt) {
        if (room == null || createdAt == null) {
            throw new IllegalArgumentException("Room and creation time are required");
        }

        this.room = room;
        this.createdAt = createdAt;
        this.completed = false;
    }

    public Rooms.Room getRoom() {
        return room;
    }

    public java.time.Instant getCreatedAt() {
        return createdAt;
    }

    public boolean isCompleted() {
        return completed;
    }

    public void complete() {
        completed = true;
    }
}

/**
 * Keeps the task list.
 */
public static class HousekeepingService {

    private final java.util.Map<String, HousekeepingTask> tasks =
            new java.util.LinkedHashMap<>();

    private final java.time.Clock clock;

    public HousekeepingService(java.time.Clock clock) {
        if (clock == null) {
            throw new IllegalArgumentException("Clock cannot be null");
        }

        this.clock = clock;
    }

    public void createTask(Rooms.Room room) {
        if (room == null) {
            throw new IllegalArgumentException("Room cannot be null");
        }

        if (room.getStatus() != Rooms.RoomStatus.DIRTY) {
            throw new IllegalStateException("Only dirty rooms need cleaning");
        }

        if (tasks.containsKey(room.getNumber())) {
            throw new IllegalStateException("Cleaning task already exists");
        }

        HousekeepingTask task =
                new HousekeepingTask(room, java.time.Instant.now(clock));

        tasks.put(room.getNumber(), task);
    }

    public void removeTask(Rooms.Room room) {
        if (room == null) {
            throw new IllegalArgumentException("Room cannot be null");
        }

        tasks.remove(room.getNumber());
    }

    public java.util.List<HousekeepingTask> listTasks() {
        return java.util.Collections.unmodifiableList(
                new java.util.ArrayList<>(tasks.values())
        );
    }

    public void markCleaned(Rooms.Room room) {
        if (room == null) {
            throw new IllegalArgumentException("Room cannot be null");
        }

        HousekeepingTask task = tasks.get(room.getNumber());

        if (task == null) {
            throw new IllegalStateException("No cleaning task found for this room");
        }

        if (task.isCompleted()) {
            throw new IllegalStateException("Task is already completed");
        }

        room.clean();
        task.complete();
    }
}

    /** OBSERVER: on CHECKED_OUT -> room DIRTY + HousekeepingService.createTask. */
   public static class HousekeepingListener implements BookingEventListener {

    @Override
    public void onEvent(
            com.hotelhub.common.Common.BookingEventType type,
            com.hotelhub.booking.Bookings.Booking booking) {
        // TODO: Handle checkout event.
    }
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
