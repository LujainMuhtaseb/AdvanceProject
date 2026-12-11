package com.hotelhub.rooms;

/**
 * Owner: Member 1 - Rooms.
 * Room model + FACTORY METHOD + loading rooms.txt + room repository.
 * Use with:  import com.hotelhub.rooms.Rooms.*;
 */
public final class Rooms {
    private Rooms() { }

    // ===================== MODEL =====================

    public enum RoomStatus { AVAILABLE, OCCUPIED, DIRTY, MAINTENANCE }

    /**
     * number, status. Polymorphic charges (used by Member 3, no instanceof):
     * nightlyRate(), nightlyServices(), oncePerBookingCharge().
     * Status changes: occupy(), markDirty(), clean(), isBookable(), canCheckIn().
     */
    
public abstract static class Room {

    private final String number;
    private RoomStatus status;

    protected Room(String number, RoomStatus status) {
        if (number == null || number.isBlank()) {
            throw new IllegalArgumentException("Room number cannot be empty");
        }
        if (status == null) {
            throw new IllegalArgumentException("Room status cannot be null");
        }

        this.number = number;
        this.status = status;
    }

    public String getNumber() {
        return number;
    }

    public RoomStatus getStatus() {
        return status;
    }

    public void occupy() {
        if (!canCheckIn()) {
            throw new IllegalStateException("Room cannot be occupied");
        }

        status = RoomStatus.OCCUPIED;
    }

    public void markDirty() {
        if (status != RoomStatus.OCCUPIED) {
            throw new IllegalStateException("Only occupied rooms can become dirty");
        }

        status = RoomStatus.DIRTY;
    }

    public void clean() {
        if (status != RoomStatus.DIRTY) {
            throw new IllegalStateException("Only dirty rooms can be cleaned");
        }

        status = RoomStatus.AVAILABLE;
    }

    /** Restores an occupied room to AVAILABLE when undoing check-in. */
    public void makeAvailable() {
        if (status != RoomStatus.OCCUPIED) {
            throw new IllegalStateException(
                    "Only occupied rooms can be made available");
        }
        status = RoomStatus.AVAILABLE;
    }

    /** Restores a DIRTY room to OCCUPIED when undoing check-out. */
    public void restoreOccupiedFromDirty() {
        if (status != RoomStatus.DIRTY) {
            throw new IllegalStateException(
                    "Only dirty rooms can be restored to occupied");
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


    /**
     * Gets Map<String, RoomFactory> from Main and reads rooms.txt
     * (TYPE;NUMBER[;STATUS], lines with # are comments).
     * Must NOT change when a new room type is added.
     */
    
public static class RoomLoader {

    public static java.util.List<Room> loadRooms(
            String filePath,
            java.util.Map<String, RoomFactory> factories) {

        java.util.List<Room> rooms = new java.util.ArrayList<>();

        try (java.io.BufferedReader reader =
                     new java.io.BufferedReader(
                             new java.io.FileReader(filePath))) {

            String line;

            while ((line = reader.readLine()) != null) {

                line = line.trim();

                // Skip empty lines and comments
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }

                String[] parts = line.split(";");

                if (parts.length < 2 || parts.length > 3) {
                    throw new IllegalArgumentException(
                            "Invalid room data: " + line);
                }

                String type = parts[0].trim().toUpperCase();
                String number = parts[1].trim();

                RoomStatus status = RoomStatus.AVAILABLE;

                if (parts.length == 3 && !parts[2].isBlank()) {
                    status = RoomStatus.valueOf(
                            parts[2].trim().toUpperCase());
                }

                RoomFactory factory = factories.get(type);

                if (factory == null) {
                    throw new IllegalArgumentException(
                            "Unknown room type: " + type);
                }

                rooms.add(factory.createRoom(number, status));
            }

        } catch (java.io.IOException e) {
            throw new IllegalStateException(
                    "Could not read rooms file: " + filePath, e);
        }

        return rooms;
    }
}


    // ===================== REPOSITORY =====================

    /** save, findByNumber, findAll (unmodifiable). */
    
/** save, findByNumber, findAll (unmodifiable). */
public interface RoomRepository {

    void save(Room room);

    java.util.Optional<Room> findByNumber(String number);

    java.util.List<Room> findAll();
}

public static class InMemoryRoomRepository implements RoomRepository {

    private final java.util.Map<String, Room> rooms =
            new java.util.LinkedHashMap<>();

    @Override
    public void save(Room room) {
        if (room == null) {
            throw new IllegalArgumentException("Room cannot be null");
        }

        if (rooms.containsKey(room.getNumber())) {
            throw new IllegalArgumentException("Room already exists");
        }

        rooms.put(room.getNumber(), room);
    }

    @Override
    public java.util.Optional<Room> findByNumber(String number) {
        return java.util.Optional.ofNullable(rooms.get(number));
    }

    @Override
    public java.util.List<Room> findAll() {
        return java.util.Collections.unmodifiableList(
                new java.util.ArrayList<>(rooms.values())
        );
    }
}

}
