package com.hotelhub;

import java.io.FileReader;
import java.io.IOException;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Scanner;

import com.hotelhub.booking.Bookings.MembershipLevel;
import com.hotelhub.common.Common.BookingEventListener;
import com.hotelhub.pricing.Payments.EmailNotificationListener;
import com.hotelhub.pricing.Payments.GlobalPayAdapter;
import com.hotelhub.pricing.Payments.ManagerMenu;
import com.hotelhub.pricing.Payments.PayFastAdapter;
import com.hotelhub.pricing.Payments.PaymentGateway;
import com.hotelhub.pricing.Payments.PaymentService;
import com.hotelhub.pricing.Payments.RevenueCalculator;
import com.hotelhub.pricing.Payments.SmsNotificationListener;
import com.hotelhub.pricing.Pricing.GoldRefundPolicy;
import com.hotelhub.pricing.Pricing.PricingPolicy;
import com.hotelhub.pricing.Pricing.PricingService;
import com.hotelhub.pricing.Pricing.RamadanOfferPolicy;
import com.hotelhub.pricing.Pricing.RefundPolicy;
import com.hotelhub.pricing.Pricing.StandardPricingPolicy;
import com.hotelhub.pricing.Pricing.StandardRefundPolicy;
import com.thirdparty.GlobalPayGateway;
import com.thirdparty.PayFastClient;

/**
 * Composition root: the ONLY place that creates concrete objects
 * and passes them through constructors.
 */
public class Main {
    public static void main(String[] args) throws IOException {

        // ---- Shared ----
        Clock clock = Clock.systemDefaultZone();
        Scanner scanner = new Scanner(System.in);

        // ---- Member 1: rooms & housekeeping ----
        // (RoomRepository, factories, RoomLoader, HousekeepingService, ReportService ...)

        // ---- Member 2: booking ----
        // (BookingRepository, AuditLog, BookingService, CommandHistory ...)



        

        // ---- Member 3: pricing & payments ----
        PricingPolicy standard = new StandardPricingPolicy();
        PricingPolicy ramadan = new RamadanOfferPolicy();
        PricingService pricingService = new PricingService(standard);

        Properties config = new Properties();
        config.load(new FileReader("hotelhub.properties"));
        String provider = config.getProperty("payment.provider", "PAYFAST");

        Map<String, PaymentGateway> gateways = Map.of(
                "PAYFAST", new PayFastAdapter(new PayFastClient(), "merchant-key"),
                "GLOBALPAY", new GlobalPayAdapter(new GlobalPayGateway(), "api-token"));

        Map<MembershipLevel, RefundPolicy> refundPolicies = Map.of(
                MembershipLevel.REGULAR, new StandardRefundPolicy(),
                MembershipLevel.SILVER, new StandardRefundPolicy(),
                MembershipLevel.GOLD, new GoldRefundPolicy());

        PaymentService paymentService = new PaymentService(gateways, provider, refundPolicies, clock);
        RevenueCalculator revenueCalculator = new RevenueCalculator();   // بتاخده البنت الأولى بالـ ReportService

        BookingEventListener email = new EmailNotificationListener();
        BookingEventListener sms = new SmsNotificationListener();

        ManagerMenu managerMenu = new ManagerMenu(scanner, pricingService,
                List.of(standard, ramadan), paymentService, reportService);

    }
}