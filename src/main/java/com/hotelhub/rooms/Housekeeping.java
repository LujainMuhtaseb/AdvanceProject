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

        HousekeepingTask existing = tasks.get(room.getNumber());
        if (existing != null && !existing.isCompleted()) {
            throw new IllegalStateException("Cleaning task already exists");
        }

        HousekeepingTask task =
                new HousekeepingTask(room, java.time.Instant.now(clock));

        tasks.put(room.getNumber(), task);
    }

    public boolean hasTask(Rooms.Room room) {
        if (room == null) return false;
        HousekeepingTask t = tasks.get(room.getNumber());
        return t != null && !t.isCompleted();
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
        private final HousekeepingService housekeepingService;

        public HousekeepingListener(HousekeepingService housekeepingService) {
            this.housekeepingService = java.util.Objects.requireNonNull(housekeepingService);
        }

        @Override
        public void onEvent(
                com.hotelhub.common.Common.BookingEventType type,
                com.hotelhub.booking.Bookings.Booking booking) {
            if (type == com.hotelhub.common.Common.BookingEventType.CHECKED_OUT
                    && !housekeepingService.hasTask(booking.room())) {
                housekeepingService.createTask(booking.room());
            }
        }
    }

    /** Console: list tasks and mark rooms as cleaned. */
    public static class HousekeepingMenu {
        private final HousekeepingService housekeepingService;
        private final java.util.Scanner scanner;

        public HousekeepingMenu(HousekeepingService housekeepingService,
                                java.util.Scanner scanner) {
            this.housekeepingService = java.util.Objects.requireNonNull(housekeepingService);
            this.scanner = java.util.Objects.requireNonNull(scanner);
        }

        public void show() {
            boolean back = false;
            while (!back) {
                System.out.println("\n--- Housekeeping Menu ---");
                System.out.println("1. List cleaning tasks");
                System.out.println("2. Mark room as cleaned");
                System.out.println("0. Back");
                System.out.print("Select option: ");
                String choice = scanner.nextLine().trim();
                try {
                    switch (choice) {
                        case "1" -> {
                            java.util.List<HousekeepingTask> current = housekeepingService.listTasks();
                            if (current.isEmpty()) {
                                System.out.println("No housekeeping tasks.");
                            } else {
                                for (HousekeepingTask task : current) {
                                    System.out.println("Room=" + task.getRoom().getNumber()
                                            + " | Status=" + task.getRoom().getStatus()
                                            + " | Completed=" + task.isCompleted()
                                            + " | Created=" + task.getCreatedAt());
                                }
                            }
                        }
                        case "2" -> {
                            System.out.print("Room number: ");
                            String number = scanner.nextLine().trim();
                            HousekeepingTask task = housekeepingService.listTasks().stream()
                                    .filter(t -> t.getRoom().getNumber().equals(number))
                                    .findFirst()
                                    .orElseThrow(() -> new IllegalStateException("No task for room " + number));
                            housekeepingService.markCleaned(task.getRoom());
                            System.out.println("Room " + number + " is now AVAILABLE.");
                        }
                        case "0" -> back = true;
                        default -> System.out.println("Invalid option.");
                    }
                } catch (RuntimeException ex) {
                    System.out.println("Action failed: " + ex.getMessage());
                }
            }
        }
    }

    /**
     * monthlyReport(YearMonth): occupancy = booked room-nights / (rooms x days in month)
     * + revenue (method written by Member 3). Prints to console and writes a .txt file.
     */
    public static class ReportService {
        private final Rooms.RoomRepository roomRepository;
        private final com.hotelhub.booking.Bookings.BookingRepository bookingRepository;
        private final com.hotelhub.pricing.Payments.RevenueCalculator revenueCalculator;

        public ReportService(
                Rooms.RoomRepository roomRepository,
                com.hotelhub.booking.Bookings.BookingRepository bookingRepository,
                com.hotelhub.pricing.Payments.RevenueCalculator revenueCalculator) {
            this.roomRepository = java.util.Objects.requireNonNull(roomRepository);
            this.bookingRepository = java.util.Objects.requireNonNull(bookingRepository);
            this.revenueCalculator = java.util.Objects.requireNonNull(revenueCalculator);
        }

        public void printMonthlyReport(java.time.YearMonth month) {
            java.time.LocalDate monthStart = month.atDay(1);
            java.time.LocalDate monthEnd = month.plusMonths(1).atDay(1);
            long bookedNights = 0;

            for (com.hotelhub.booking.Bookings.Booking booking : bookingRepository.findAll()) {
                com.hotelhub.booking.Bookings.BookingStatus status = booking.status();
                if (status != com.hotelhub.booking.Bookings.BookingStatus.CONFIRMED
                        && status != com.hotelhub.booking.Bookings.BookingStatus.CHECKED_IN
                        && status != com.hotelhub.booking.Bookings.BookingStatus.CHECKED_OUT) {
                    continue;
                }
                java.time.LocalDate start = booking.dateRange().checkIn().isAfter(monthStart)
                        ? booking.dateRange().checkIn() : monthStart;
                java.time.LocalDate end = booking.dateRange().checkOut().isBefore(monthEnd)
                        ? booking.dateRange().checkOut() : monthEnd;
                if (end.isAfter(start)) {
                    bookedNights += java.time.temporal.ChronoUnit.DAYS.between(start, end);
                }
            }

            long capacity = (long) roomRepository.findAll().size() * month.lengthOfMonth();
            double occupancy = capacity == 0 ? 0.0 : (double) bookedNights / capacity * 100.0;
            com.hotelhub.pricing.Pricing.Money revenue =
                    revenueCalculator.revenueFor(month, bookingRepository.findAll());

            String report = String.format(
                    java.util.Locale.ROOT,
                    "Monthly report: %s%nOccupancy rate: %.2f%%%nRevenue: %s%n",
                    month, occupancy, revenue);
            System.out.print(report);
            try {
                java.nio.file.Files.writeString(
                        java.nio.file.Path.of("monthly-report-" + month + ".txt"), report);
            } catch (java.io.IOException e) {
                throw new IllegalStateException("Could not write monthly report", e);
            }
        }
    }
}
 