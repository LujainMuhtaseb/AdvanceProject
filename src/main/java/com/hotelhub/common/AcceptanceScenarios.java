package com.hotelhub.common;
import com.hotelhub.booking.Bookings.MembershipLevel;
import com.hotelhub.common.Common.PaymentDeclinedException;
import com.hotelhub.pricing.Payments.*;
import com.hotelhub.pricing.Pricing.*;
import com.thirdparty.GlobalPayGateway;
import com.thirdparty.PayFastClient;
import java.math.BigDecimal;
import java.time.*;
import java.util.Map;

public class AcceptanceScenarios {
    public void runAll() {
        runPricingAndPaymentScenarios();
    }








    
    // ---- Member 3: P1-P5, Y1-Y3, R1-R5 ----

    private static final BigDecimal REGULAR = new BigDecimal("1.00");
    private static final BigDecimal SILVER = new BigDecimal("0.95");
    private static final BigDecimal GOLD = new BigDecimal("0.90");

    private void runPricingAndPaymentScenarios() {
        System.out.println("\n=== Pricing ===");
        PricingService pricing = new PricingService(new StandardPricingPolicy());

        PriceRequest p1 = new PriceRequest(Money.of(150), 3, LocalDate.of(2027, 3, 10), REGULAR, false, false, false);
        PriceRequest p2 = new PriceRequest(Money.of(180), 2, LocalDate.of(2026, 11, 5), SILVER, true, false, false);
        PriceRequest p3 = new PriceRequest(Money.of(1465), 8, LocalDate.of(2027, 7, 1), GOLD, false, true, true);
        Money t1 = pricing.calculateTotal(p1);
        Money t2 = pricing.calculateTotal(p2);
        Money t3 = pricing.calculateTotal(p3);
        check("P1", t1, "174.00");
        check("P2", t2, "231.42");
        check("P3", t3, "1702.56");

        pricing.setPolicy(new RamadanOfferPolicy());
        PriceRequest p4 = new PriceRequest(Money.of(270), 3, LocalDate.of(2027, 2, 15), REGULAR, false, false, false);
        check("P4", pricing.calculateTotal(p4), "266.22");
        check("P5 (P2 stored total)", t2, "231.42");   // the booking keeps its stored total
        pricing.setPolicy(new StandardPricingPolicy());

        System.out.println("\n=== Payments ===");
        Map<String, PaymentGateway> gateways = Map.of(
                "PAYFAST", new PayFastAdapter(new PayFastClient(), "demo-key"),
                "GLOBALPAY", new GlobalPayAdapter(new GlobalPayGateway(), "demo-token"));
        Map<MembershipLevel, RefundPolicy> refunds = Map.of(
                MembershipLevel.REGULAR, new StandardRefundPolicy(),
                MembershipLevel.SILVER, new StandardRefundPolicy(),
                MembershipLevel.GOLD, new GoldRefundPolicy());
        PaymentService payments = new PaymentService(gateways, "PAYFAST", refunds,
                Clock.fixed(Instant.parse("2027-03-01T10:00:00Z"), ZoneOffset.UTC));

        Payment y1 = payments.pay(t1, "P1");
        check("Y1", y1.amount(), "174.00");

        PriceRequest y2 = new PriceRequest(Money.of(3625), 20, LocalDate.of(2026, 11, 1), REGULAR, false, false, false);
        Money t2y = pricing.calculateTotal(y2);
        check("Y2 total", t2y, "3784.50");
        payments.switchProvider("GLOBALPAY");
        try {
            payments.pay(t2y, "Y2");
            System.out.println("[FAIL] Y2 expected: declined");
        } catch (PaymentDeclinedException e) {
            System.out.println("[PASS] Y2 declined -> " + e.getMessage());
        }
        payments.switchProvider("PAYFAST");
        check("Y3", payments.pay(t2y, "Y3").amount(), "3784.50");

        System.out.println("\n=== Refunds (check-in 10 March) ===");
        LocalDate march10 = LocalDate.of(2027, 3, 10);
        RefundPolicy standard = new StandardRefundPolicy();
        check("R1", standard.refundFor(t1, march10, LocalDate.of(2027, 3, 1)), "174.00");
        check("R2", standard.refundFor(t1, march10, LocalDate.of(2027, 3, 6)), "87.00");
        check("R3", standard.refundFor(t1, march10, LocalDate.of(2027, 3, 9)), "0.00");
        check("R4", new GoldRefundPolicy().refundFor(t3, march10, LocalDate.of(2027, 3, 9)), "1702.56");
        check("R1 through PaymentService", payments.refund(y1, MembershipLevel.REGULAR, march10), "174.00");
    }

    private void check(String id, Money actual, String expected) {
        String result = actual.equals(Money.of(expected)) ? "PASS" : "FAIL";
        System.out.println("[" + result + "] " + id + "  expected " + expected + "  actual " + actual);
    }
}