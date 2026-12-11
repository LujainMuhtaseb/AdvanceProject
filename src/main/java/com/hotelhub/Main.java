package com.hotelhub;

import com.hotelhub.booking.BookingLifecycle;
import com.hotelhub.booking.Bookings;
import com.hotelhub.booking.Bookings.MembershipLevel;
import com.hotelhub.common.Common.BookingEventListener;
import com.hotelhub.common.AcceptanceScenarios;
import com.hotelhub.pricing.Payments;
import com.hotelhub.pricing.Pricing;
import com.hotelhub.rooms.Housekeeping;
import com.hotelhub.rooms.Rooms;
import com.thirdparty.GlobalPayGateway;
import com.thirdparty.PayFastClient;

import java.io.FileReader;
import java.io.IOException;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) throws IOException {
        Clock clock = Clock.systemDefaultZone();
        Scanner scanner = new Scanner(System.in);

        // Rooms and repositories
        Rooms.InMemoryRoomRepository roomRepository = new Rooms.InMemoryRoomRepository();
        Map<String, Rooms.RoomFactory> factories = Map.of(
                "SINGLE", new Rooms.SingleRoomFactory(),
                "DOUBLE", new Rooms.DoubleRoomFactory(),
                "SUITE", new Rooms.SuiteRoomFactory()
        );
        for (Rooms.Room room : Rooms.RoomLoader.loadRooms("rooms.txt", factories)) {
            roomRepository.save(room);
        }
        Bookings.BookingRepository bookingRepository =
                new Bookings.InMemoryBookingRepository();

        // Pricing and payment
        Pricing.PricingPolicy standard = new Pricing.StandardPricingPolicy();
        Pricing.PricingPolicy ramadan = new Pricing.RamadanOfferPolicy();
        Pricing.PricingService pricingService = new Pricing.PricingService(standard);

        Properties config = new Properties();
        try (FileReader reader = new FileReader("hotelhub.properties")) {
            config.load(reader);
        }
        String provider = config.getProperty("payment.provider", "PAYFAST").trim().toUpperCase();

        Map<String, Payments.PaymentGateway> gateways = Map.of(
                "PAYFAST", new Payments.PayFastAdapter(new PayFastClient(), "merchant-key"),
                "GLOBALPAY", new Payments.GlobalPayAdapter(new GlobalPayGateway(), "api-token")
        );
        Map<MembershipLevel, Pricing.RefundPolicy> refundPolicies = Map.of(
                MembershipLevel.REGULAR, new Pricing.StandardRefundPolicy(),
                MembershipLevel.SILVER, new Pricing.StandardRefundPolicy(),
                MembershipLevel.GOLD, new Pricing.GoldRefundPolicy()
        );
        Payments.PaymentService paymentService = new Payments.PaymentService(
                gateways, provider, refundPolicies, clock
        );

        // Services
        Bookings.BookingService bookingService = new Bookings.BookingService(
                bookingRepository, roomRepository, pricingService, paymentService, clock
        );
        Housekeeping.HousekeepingService housekeepingService =
                new Housekeeping.HousekeepingService(clock);
        Payments.RevenueCalculator revenueCalculator = new Payments.RevenueCalculator();
        Housekeeping.ReportService reportService = new Housekeeping.ReportService(
                roomRepository, bookingRepository, revenueCalculator
        );

        // Observer listeners
        BookingLifecycle.AuditLog auditLog = new BookingLifecycle.AuditLog(clock);
        List<BookingEventListener> listeners = List.of(
                new Payments.EmailNotificationListener(),
                new Payments.SmsNotificationListener(),
                new Housekeeping.HousekeepingListener(housekeepingService),
                new BookingLifecycle.AuditLogListener(auditLog)
        );
        for (BookingEventListener listener : listeners) {
            bookingService.addListener(listener);
        }

        // Manager and housekeeping menus
        Payments.ManagerMenu managerMenu = new Payments.ManagerMenu(
                scanner, pricingService, List.of(standard, ramadan),
                paymentService, reportService
        );
        Housekeeping.HousekeepingMenu housekeepingMenu =
                new Housekeeping.HousekeepingMenu(housekeepingService, scanner);

        // Command pattern and receptionist menu
        BookingLifecycle.CommandHistory commandHistory =
                new BookingLifecycle.CommandHistory(auditLog);
        BookingLifecycle.HousekeepingTaskPort housekeepingPort =
                new BookingLifecycle.HousekeepingTaskPort() {
                    @Override
                    public void onCheckOut(Rooms.Room room, Bookings.Booking booking) {
                        if (!housekeepingService.hasTask(room)) {
                            housekeepingService.createTask(room);
                        }
                    }

                    @Override
                    public void onUndoCheckOut(Rooms.Room room, Bookings.Booking booking) {
                        housekeepingService.removeTask(room);
                    }
                };

        BookingLifecycle.ReceptionistMenu receptionistMenu =
                new BookingLifecycle.ReceptionistMenu(
                        bookingService, bookingRepository, roomRepository,
                        commandHistory, housekeepingPort, listeners
                );

        BookingLifecycle.ExternalMenusPort externalMenus =
                new BookingLifecycle.ExternalMenusPort() {
                    @Override
                    public void openHousekeepingMenu(Scanner input) {
                        housekeepingMenu.show();
                    }

                    @Override
                    public void openManagerMenu(Scanner input) {
                        managerMenu.show();
                    }

                    @Override
                    public void runAcceptanceScenarios() {
                        new AcceptanceScenarios().runAll();
                    }
                };

        BookingLifecycle.ConsoleMenu consoleMenu =
                new BookingLifecycle.ConsoleMenu(receptionistMenu, externalMenus, auditLog);

        System.out.println("HotelHub loaded " + roomRepository.findAll().size() + " rooms.");
        consoleMenu.start(scanner);
    }
}
