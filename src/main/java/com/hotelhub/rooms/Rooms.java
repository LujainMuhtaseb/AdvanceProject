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
    }

    /** 50 per night. */
    public static class SingleRoom extends Room {
    }

    /** 80 per night + breakfast for two 10 per night. */
    public static class DoubleRoom extends Room {
    }

    /** 150 per night + butler 30 per night + welcome basket 25 once. */
    public static class SuiteRoom extends Room {
    }

    // ===================== FACTORY METHOD =====================

    /** FACTORY METHOD: Room createRoom(String number, RoomStatus status). */
    public interface RoomFactory {
    }

    public static class SingleRoomFactory implements RoomFactory {
    }

    public static class DoubleRoomFactory implements RoomFactory {
    }

    public static class SuiteRoomFactory implements RoomFactory {
    }

    /**
     * Gets Map<String, RoomFactory> from Main and reads rooms.txt
     * (TYPE;NUMBER[;STATUS], lines with # are comments).
     * Must NOT change when a new room type is added.
     */
    public static class RoomLoader {
    }

    // ===================== REPOSITORY =====================

    /** save, findByNumber, findAll (unmodifiable). */
    public interface RoomRepository {
    }

    public static class InMemoryRoomRepository implements RoomRepository {
    }
}
