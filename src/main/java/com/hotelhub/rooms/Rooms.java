
package com.hotelhub.rooms;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class Rooms {

    private Rooms() {
    }

    // ===================== MODEL =====================

    public enum RoomStatus {
        AVAILABLE,
        OCCUPIED,
        DIRTY,
        MAINTENANCE
    }

    public abstract static class Room {

        private final String number;
        private RoomStatus status;

        protected Room(String number, RoomStatus status) {

            if (number == null || number.isBlank()) {
                throw new IllegalArgumentException(
                        "Room number cannot be empty"
                );
            }

            if (status == null) {
                throw new IllegalArgumentException(
                        "Room status cannot be null"
                );
            }

            this.number = number.trim();
            this.status = status;
        }

        public String getNumber() {
            return number;
        }

        // Compatibility with Bookings.java
        public String number() {
            return number;
        }

        public RoomStatus getStatus() {
            return status;
        }

        public void occupy() {

            if (!canCheckIn()) {
                throw new IllegalStateException(
                        "Room cannot be occupied"
                );
            }

            status = RoomStatus.OCCUPIED;
        }

        public void markDirty() {

            if (status != RoomStatus.OCCUPIED) {
                throw new IllegalStateException(
                        "Only occupied rooms can become dirty"
                );
            }

            status = RoomStatus.DIRTY;
        }

        public void clean() {

            if (status != RoomStatus.DIRTY) {
                throw new IllegalStateException(
                        "Only dirty rooms can be cleaned"
                );
            }

            status = RoomStatus.AVAILABLE;
        }

        // Used when undoing check-in:
        // OCCUPIED -> AVAILABLE
        public void makeAvailable() {

            if (status != RoomStatus.OCCUPIED) {
                throw new IllegalStateException(
                        "Only occupied rooms can become available"
                );
            }

            status = RoomStatus.AVAILABLE;
        }

        // Used when undoing check-out:
        // DIRTY -> OCCUPIED
        public void restoreOccupiedFromDirty() {

            if (status != RoomStatus.DIRTY) {
                throw new IllegalStateException(
                        "Only dirty rooms can be restored to occupied"
                );
            }

            status = RoomStatus.OCCUPIED;
        }

        public boolean isBookable() {
            return status == RoomStatus.AVAILABLE;
        }

        public boolean canCheckIn() {
            return status == RoomStatus.AVAILABLE;
        }

        public abstract java.math.BigDecimal nightlyRate();

        public abstract java.math.BigDecimal nightlyServices();

        public abstract java.math.BigDecimal oncePerBookingCharge();
    }

    // ===================== ROOM TYPES =====================

    // Single Room: 50 per night

    public static class SingleRoom extends Room {

        public SingleRoom(String number, RoomStatus status) {
            super(number, status);
        }

        @Override
        public java.math.BigDecimal nightlyRate() {
            return new java.math.BigDecimal("50.00");
        }

        @Override
        public java.math.BigDecimal nightlyServices() {
            return java.math.BigDecimal.ZERO;
        }

        @Override
        public java.math.BigDecimal oncePerBookingCharge() {
            return java.math.BigDecimal.ZERO;
        }
    }

    // Double Room: 80 per night + breakfast 10 per night

    public static class DoubleRoom extends Room {

        public DoubleRoom(String number, RoomStatus status) {
            super(number, status);
        }

        @Override
        public java.math.BigDecimal nightlyRate() {
            return new java.math.BigDecimal("80.00");
        }

        @Override
        public java.math.BigDecimal nightlyServices() {
            return new java.math.BigDecimal("10.00");
        }

        @Override
        public java.math.BigDecimal oncePerBookingCharge() {
            return java.math.BigDecimal.ZERO;
        }
    }

    // Suite: 150 per night + butler 30 per night
    // + welcome basket 25 once per booking

    public static class SuiteRoom extends Room {

        public SuiteRoom(String number, RoomStatus status) {
            super(number, status);
        }

        @Override
        public java.math.BigDecimal nightlyRate() {
            return new java.math.BigDecimal("150.00");
        }

        @Override
        public java.math.BigDecimal nightlyServices() {
            return new java.math.BigDecimal("30.00");
        }

        @Override
        public java.math.BigDecimal oncePerBookingCharge() {
            return new java.math.BigDecimal("25.00");
        }
    }

    // ===================== FACTORY METHOD =====================

    public interface RoomFactory {

        Room createRoom(String number, RoomStatus status);
    }

    public static class SingleRoomFactory implements RoomFactory {

        @Override
        public Room createRoom(String number, RoomStatus status) {
            return new SingleRoom(number, status);
        }
    }

    public static class DoubleRoomFactory implements RoomFactory {

        @Override
        public Room createRoom(String number, RoomStatus status) {
            return new DoubleRoom(number, status);
        }
    }

    public static class SuiteRoomFactory implements RoomFactory {

        @Override
        public Room createRoom(String number, RoomStatus status) {
            return new SuiteRoom(number, status);
        }
    }

    // ===================== ROOM LOADER =====================

    public static class RoomLoader {

        /**
         * Reads:
         * TYPE;NUMBER
         * TYPE;NUMBER;STATUS
         *
         * Empty lines and lines starting with # are ignored.
         */

        public static List<Room> loadRooms(
                String filePath,
                Map<String, RoomFactory> factories) {

            if (filePath == null || filePath.isBlank()) {
                throw new IllegalArgumentException(
                        "File path cannot be empty"
                );
            }

            if (factories == null) {
                throw new IllegalArgumentException(
                        "Factories map cannot be null"
                );
            }

            List<Room> rooms = new ArrayList<>();

            try (BufferedReader reader =
                         Files.newBufferedReader(
                                 Path.of(filePath),
                                 StandardCharsets.UTF_8
                         )) {

                String line;

                while ((line = reader.readLine()) != null) {

                    line = line.trim();

                    // Ignore empty lines and comments
                    if (line.isEmpty() || line.startsWith("#")) {
                        continue;
                    }

                    String[] parts = line.split(";", -1);

                    if (parts.length < 2 || parts.length > 3) {
                        throw new IllegalArgumentException(
                                "Invalid room data: " + line
                        );
                    }

                    String type = parts[0].trim().toUpperCase();
                    String number = parts[1].trim();

                    if (type.isEmpty() || number.isEmpty()) {
                        throw new IllegalArgumentException(
                                "Room type or number is empty: " + line
                        );
                    }

                    RoomStatus status = RoomStatus.AVAILABLE;

                    if (parts.length == 3 && !parts[2].isBlank()) {

                        try {
                            status = RoomStatus.valueOf(
                                    parts[2].trim().toUpperCase()
                            );
                        } catch (IllegalArgumentException e) {
                            throw new IllegalArgumentException(
                                    "Invalid room status in line: " + line,
                                    e
                            );
                        }
                    }

                    RoomFactory factory = factories.get(type);

                    if (factory == null) {
                        throw new IllegalArgumentException(
                                "Unknown room type: " + type
                        );
                    }

                    rooms.add(
                            factory.createRoom(number, status)
                    );
                }

            } catch (IOException e) {
                throw new IllegalStateException(
                        "Could not read rooms file: " + filePath,
                        e
                );
            }

            return rooms;
        }
    }

    // ===================== REPOSITORY =====================

    public interface RoomRepository {

        void save(Room room);

        Optional<Room> findByNumber(String number);

        List<Room> findAll();
    }

    public static class InMemoryRoomRepository
            implements RoomRepository {

        private final Map<String, Room> rooms =
                new LinkedHashMap<>();

        @Override
        public void save(Room room) {

            if (room == null) {
                throw new IllegalArgumentException(
                        "Room cannot be null"
                );
            }

            if (rooms.containsKey(room.number())) {
                throw new IllegalArgumentException(
                        "Room already exists: " + room.number()
                );
            }

            rooms.put(room.number(), room);
        }

        @Override
        public Optional<Room> findByNumber(String number) {

            if (number == null) {
                return Optional.empty();
            }

            return Optional.ofNullable(rooms.get(number));
        }

        @Override
        public List<Room> findAll() {

            return Collections.unmodifiableList(
                    new ArrayList<>(rooms.values())
            );
        }
    }
}
