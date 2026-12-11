package com.hotelhub.common;

import com.hotelhub.booking.Bookings.*;
import com.hotelhub.booking.BookingLifecycle.*;
import com.hotelhub.common.Common.*;
import com.hotelhub.rooms.Rooms.*;
import com.hotelhub.rooms.Housekeeping;
import com.hotelhub.pricing.Pricing.*;
import com.hotelhub.pricing.Payments.*;
import com.thirdparty.GlobalPayGateway;
import com.thirdparty.PayFastClient;


import java.time.*;
import java.util.*;

/**
 * Runs the acceptance scenarios from Appendix A for all three team members.
 * Each check prints the expected and actual result.
 */
public class AcceptanceScenarios {
    private int passed;
    private int failed;

    public void runAll() {
        passed = 0;
        failed = 0;
        System.out.println("\n========== HOTELHUB ACCEPTANCE TESTS ==========");
        runMember1Scenarios();
        runMember2Scenarios();
        runMember3Scenarios();
        System.out.println("\n========== SUMMARY: " + passed + " PASS, " + failed + " FAIL ==========");
    }

    private void runMember1Scenarios() {
        System.out.println("\n=== MEMBER 1: ROOMS & HOUSEKEEPING (L1-L3) ===");
        Fixture f = fixture(LocalDate.of(2027, 3, 10));
        Guest guest = guest(f.service, "L Test", "l@test.com", null, MembershipLevel.REGULAR);

        Room room201 = f.rooms.findByNumber("201").orElseThrow();
        create(f.service, guest, room201, "2027-03-10", "2027-03-13");
        boolean overlapRejected = false;
        String overlapMessage = "";
        try {
            create(f.service, guest, room201, "2027-03-12", "2027-03-14");
        } catch (RoomNotAvailableException ex) {
            overlapRejected = true;
            overlapMessage = ex.getMessage();
        }
        check("L1 overlapping dates rejected", overlapRejected, true, overlapMessage);

        Booking adjacent = null;
        boolean adjacentAccepted = false;
        try {
            adjacent = create(f.service, guest, room201, "2027-03-13", "2027-03-15");
            adjacentAccepted = adjacent != null;
        } catch (RuntimeException ignored) { }
        check("L2 checkout/check-in same day accepted", adjacentAccepted, true, "");

        Room room302 = f.rooms.findByNumber("302").orElseThrow();
        boolean maintenanceRejected = false;
        String maintenanceMessage = "";
        try {
            create(f.service, guest, room302, "2027-03-10", "2027-03-12");
        } catch (RoomNotAvailableException ex) {
            maintenanceRejected = true;
            maintenanceMessage = ex.getMessage();
        }
        check("L3 maintenance room rejected", maintenanceRejected, true, maintenanceMessage);


    }

    private void runMember2Scenarios() {
        System.out.println("\n=== MEMBER 2: BOOKING, LIFECYCLE & UNDO/REDO (L4-L5, L7-L8, U1-U3) ===");

        // L4: a pending booking cannot be checked in.
        Fixture l4 = fixture(LocalDate.of(2027, 3, 10));
        Room r4 = new SingleRoom("401", RoomStatus.AVAILABLE);
        l4.rooms.save(r4);
        Booking pending = create(l4.service, guest(l4.service, "Pending", "p@test.com", null,
                MembershipLevel.REGULAR), r4, "2027-03-10", "2027-03-12");
        boolean l4Rejected = false;
        try { l4.service.checkIn(pending.id()); }
        catch (InvalidStateTransitionException ex) { l4Rejected = true; }
        check("L4 check-in pending booking rejected", l4Rejected, true, pending.status().toString());

        // L5: complete lifecycle, listeners, audit and housekeeping.
        Fixture l5 = fixture(LocalDate.of(2027, 3, 10));
        Room r5 = new SingleRoom("501", RoomStatus.AVAILABLE);
        l5.rooms.save(r5);
        Housekeeping.HousekeepingService hk = new Housekeeping.HousekeepingService(l5.clock);
        l5.service.addListener(new Housekeeping.HousekeepingListener(hk));
        AuditLog audit = new AuditLog(l5.clock);
        l5.service.addListener(new AuditLogListener(audit));
        l5.service.addListener(new EmailNotificationListener());
        l5.service.addListener(new SmsNotificationListener());
        java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
        java.io.PrintStream original = System.out;
        System.setOut(new java.io.PrintStream(output));
        CommandHistory history = new CommandHistory(audit);
        HousekeepingTaskPort undoPort = new HousekeepingTaskPort() {
            public void onCheckOut(Room room, Booking booking) { }
            public void onUndoCheckOut(Room room, Booking booking) { hk.removeTask(room); }
        };
        Booking flow;
        try {
        flow = create(l5.service,
                guest(l5.service, "Full Flow", "flow@test.com", "0599000000", MembershipLevel.REGULAR),
                r5, "2027-03-10", "2027-03-11");
        l5.service.pay(flow.id());
        l5.service.checkIn(flow.id());
        history.execute(new CheckOutCommand(l5.service, flow.id(), undoPort));
        } finally { System.setOut(original); }
        String notifications = output.toString();
        System.out.print(notifications);
        boolean l5Ok = flow.status() == BookingStatus.CHECKED_OUT
                && r5.getStatus() == RoomStatus.DIRTY
                && hk.hasTask(r5)
                && notifications.lines().filter(line -> line.startsWith("[EMAIL]")).count() == 4
                && notifications.lines().filter(line -> line.startsWith("[SMS]")).count() == 4
                && audit.entries().size() >= 4;
        check("L5 full booking flow, room, task, notifications, audit", l5Ok, true,
                "status=" + flow.status() + ", room=" + r5.getStatus()
                        + ", task=" + hk.hasTask(r5) + ", audit=" + audit.entries().size());

        // L7: email listener fires, SMS listener has no phone to send to.
        Fixture l7 = fixture(LocalDate.of(2027, 3, 10));
        Room r7 = new SingleRoom("701", RoomStatus.AVAILABLE);
        l7.rooms.save(r7);
        l7.service.addListener(new EmailNotificationListener());
        l7.service.addListener(new SmsNotificationListener());
        output.reset();
        System.setOut(new java.io.PrintStream(output));
        try {
        Booking noPhone = create(l7.service,
                guest(l7.service, "No Phone", "nophone@test.com", null, MembershipLevel.REGULAR),
                r7, "2027-03-10", "2027-03-11");
        l7.service.pay(noPhone.id());
        } finally { System.setOut(original); }
        String noPhoneOutput = output.toString();
        System.out.print(noPhoneOutput);
        check("L7 email sent and SMS skipped without phone", noPhoneOutput.contains("[EMAIL]") && !noPhoneOutput.contains("[SMS]"), true, "");

        // L8: invalid email is rejected by Email value object.
        boolean invalidEmailRejected = false;
        String invalidEmailMessage = "";
        try { l7.service.registerGuest("Ahmad", "ahmad.mail.com", null, MembershipLevel.REGULAR); }
        catch (InvalidEmailException ex) {
            invalidEmailRejected = true;
            invalidEmailMessage = ex.getMessage();
        }
        check("L8 invalid email rejected", invalidEmailRejected, true, invalidEmailMessage);

        // Undo and redo the actual L5 checkout before cleaning the same room.
        history.undo();
        check("U1", flow.status() == BookingStatus.CHECKED_IN && r5.getStatus() == RoomStatus.OCCUPIED && !hk.hasTask(r5), true, "");
        history.redo();
        check("U2", flow.status() == BookingStatus.CHECKED_OUT && r5.getStatus() == RoomStatus.DIRTY && hk.hasTask(r5), true, "");
        hk.markCleaned(r5);
        check("L6", r5.getStatus() == RoomStatus.AVAILABLE && !hk.hasTask(r5) && hk.listTasks().stream().anyMatch(t -> t.getRoom() == r5 && t.isCompleted()), true, "");

        // U3: refunded cancellation cannot be undone.
        Fixture u3f = fixture(LocalDate.of(2027, 3, 1));
        Room u3room = new SingleRoom("U3", RoomStatus.AVAILABLE);
        u3f.rooms.save(u3room);
        Booking u3booking = create(u3f.service,
                guest(u3f.service, "Refund", "refund@test.com", null, MembershipLevel.REGULAR),
                u3room, "2027-03-10", "2027-03-13");
        u3f.service.pay(u3booking.id());
        AuditLog u3audit = new AuditLog(u3f.clock);
        CommandHistory u3history = new CommandHistory(u3audit);
        u3history.execute(new CancelBookingCommand(u3f.service, u3booking.id()));
        boolean u3Refused = false;
        String u3Message = "";
        try { u3history.undo(); }
        catch (UndoNotAllowedException ex) {
            u3Refused = true;
            u3Message = ex.getMessage();
        }
        check("U3 undo refunded cancellation refused with explanation",
                u3Refused && u3booking.status() == BookingStatus.CANCELLED,
                true, u3Message);
    }

    private void runMember3Scenarios() {
        System.out.println("\n=== MEMBER 3: PRICING, PAYMENTS & REFUNDS (P1-P5, Y1-Y3, R1-R5) ===");
        Fixture f = fixture(LocalDate.of(2026, 1, 1));
        Booking p1 = priced(f, new SingleRoom("P1", RoomStatus.AVAILABLE), MembershipLevel.REGULAR, "2027-03-10", 3, false, false, false);
        Booking p2 = priced(f, new DoubleRoom("P2", RoomStatus.AVAILABLE), MembershipLevel.SILVER, "2026-11-05", 2, true, false, false);
        Booking p3 = priced(f, new SuiteRoom("P3", RoomStatus.AVAILABLE), MembershipLevel.GOLD, "2027-07-01", 8, false, true, true);
        checkMoney("P1", p1.total(), "174.00");
        checkMoney("P2", p2.total(), "231.42");
        checkMoney("P3", p3.total(), "1702.56");
        f.pricing.setPolicy(new RamadanOfferPolicy());
        Booking p4 = priced(f, new DoubleRoom("P4", RoomStatus.AVAILABLE), MembershipLevel.REGULAR, "2027-02-15", 3, false, false, false);
        checkMoney("P4", p4.total(), "266.22");
        checkMoney("P5", f.service.findBooking(p2.id()).total(), "231.42");
        f.pricing.setPolicy(new StandardPricingPolicy());
        f.service.pay(p1.id());
        check("Y1", p1.status() == BookingStatus.CONFIRMED && p1.payment().isPresent(), true, "");
        Booking y2 = priced(f, new SuiteRoom("Y2", RoomStatus.AVAILABLE), MembershipLevel.REGULAR, "2026-11-01", 20, false, false, false);
        checkMoney("Y2 amount", y2.total(), "3784.50");
        f.payments.switchProvider("GLOBALPAY");
        boolean declined = false;
        try { f.service.pay(y2.id()); } catch (PaymentDeclinedException ex) { declined = true; System.out.println(ex.getMessage()); }
        check("Y2", declined && y2.status() == BookingStatus.PENDING && y2.payment().isEmpty(), true, "");
        f.payments.switchProvider("PAYFAST");
        f.service.pay(y2.id());
        check("Y3", y2.status() == BookingStatus.CONFIRMED && y2.payment().isPresent(), true, "");
        refundScenario("R1", "2027-03-01", false, "174.00");
        refundScenario("R2", "2027-03-06", false, "87.00");
        refundScenario("R3", "2027-03-09", false, "0.00");
        refundScenario("R4", "2027-06-30", true, "1702.56");
        // R5 is a pending, unpaid booking: cancellation must not attempt a refund.
        Fixture r5f = fixture(LocalDate.of(2027, 3, 1));
        Room r5room = new SingleRoom("R5", RoomStatus.AVAILABLE);
        r5f.rooms.save(r5room);
        Booking unpaid = create(r5f.service, guest(r5f.service, "Unpaid", "unpaid@test.com", null,
                MembershipLevel.REGULAR), r5room, "2027-03-10", "2027-03-13");
        boolean r5Cancelled = false;
        try { r5f.service.cancel(unpaid.id()); r5Cancelled = unpaid.status() == BookingStatus.CANCELLED
                && unpaid.payment().isEmpty() && !unpaid.isRefundPaid(); }
        catch (RuntimeException ignored) { }
        check("R5 pending unpaid booking cancelled without refund", r5Cancelled, true, unpaid.status().toString());
    }

    private Booking priced(Fixture f, Room room, MembershipLevel level, String start, int nights, boolean bed, boolean pickup, boolean late) {
        f.rooms.save(room);
        LocalDate date = LocalDate.parse(start);
        return f.service.createBooking(new BookingBuilder().guest(guest(f.service, "Test", "test@example.com", null, level)).room(room).dates(date, date.plusDays(nights)).extraBed(bed).airportPickup(pickup).lateCheckout(late));
    }

    private void refundScenario(String id, String today, boolean gold, String expected) {
        Fixture f = fixture(LocalDate.parse(today));
        Booking b = priced(f, gold ? new SuiteRoom(id, RoomStatus.AVAILABLE) : new SingleRoom(id, RoomStatus.AVAILABLE), gold ? MembershipLevel.GOLD : MembershipLevel.REGULAR, gold ? "2027-07-01" : "2027-03-10", gold ? 8 : 3, false, gold, gold);
        f.service.pay(b.id());
        f.service.cancel(b.id());
        check(id, b.status() == BookingStatus.CANCELLED && b.payment().orElseThrow().refunded().equals(Money.of(expected)), true, "refund=" + b.payment().orElseThrow().refunded());
    }

    private Fixture fixture(LocalDate today) {
        Clock clock = Clock.fixed(today.atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC);
        InMemoryRoomRepository rooms = new InMemoryRoomRepository();
        InMemoryBookingRepository bookings = new InMemoryBookingRepository();
        RoomLoader.loadRooms("rooms.txt", Map.of("SINGLE", new SingleRoomFactory(), "DOUBLE", new DoubleRoomFactory(), "SUITE", new SuiteRoomFactory())).forEach(rooms::save);
        PricingService pricing = new PricingService(new StandardPricingPolicy());
        Map<String, PaymentGateway> gateways = Map.of(
                "PAYFAST", new PayFastAdapter(new PayFastClient(), "test-key"),
                "GLOBALPAY", new GlobalPayAdapter(new GlobalPayGateway(), "test-token"));
        Map<MembershipLevel, RefundPolicy> refundPolicies = Map.of(
                MembershipLevel.REGULAR, new StandardRefundPolicy(),
                MembershipLevel.SILVER, new StandardRefundPolicy(),
                MembershipLevel.GOLD, new GoldRefundPolicy());
        PaymentService payments = new PaymentService(gateways, "PAYFAST", refundPolicies, clock);
        BookingService service = new BookingService(bookings, rooms, pricing, payments, clock);
        return new Fixture(clock, rooms, service, pricing, payments);
    }

    private Guest guest(BookingService service, String name, String email, String phone, MembershipLevel level) {
        return service.registerGuest(name, email, phone, level);
    }

    private Booking create(BookingService service, Guest guest, Room room, String from, String to) {
        return service.createBooking(new BookingBuilder().guest(guest).room(room)
                .dates(LocalDate.parse(from), LocalDate.parse(to)));
    }

    private void checkMoney(String id, Money actual, String expected) {
        check(id, actual != null && actual.equals(Money.of(expected)), true,
                actual == null ? "null" : actual.toString() + " (expected " + expected + ")");
    }

    private void check(String id, boolean actual, boolean expected, String detail) {
        boolean ok = actual == expected;
        if (ok) passed++; else failed++;
        System.out.println("[" + (ok ? "PASS" : "FAIL") + "] " + id
                + " | expected=" + expected + " | actual=" + actual
                + (detail == null || detail.isBlank() ? "" : " | " + detail));
    }

    private static final class Fixture {
        final Clock clock;
        final InMemoryRoomRepository rooms;
        final PricingService pricing;
        final PaymentService payments;
        final BookingService service;
        Fixture(Clock clock, InMemoryRoomRepository rooms, BookingService service, PricingService pricing, PaymentService payments) {
            this.clock = clock; this.rooms = rooms; this.pricing = pricing; this.payments = payments; this.service = service;
        }
    }
}
