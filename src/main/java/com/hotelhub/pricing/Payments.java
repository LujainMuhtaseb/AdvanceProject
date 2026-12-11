package com.hotelhub.pricing;
import com.hotelhub.booking.Bookings.Booking;
import com.hotelhub.booking.Bookings.BookingStatus;
import com.hotelhub.booking.Bookings.MembershipLevel;
import com.hotelhub.common.Common.BookingEventListener;
import com.hotelhub.common.Common.BookingEventType;
import com.hotelhub.common.Common.PaymentDeclinedException;
import com.hotelhub.pricing.Pricing.Money;
import com.hotelhub.pricing.Pricing.PricingPolicy;
import com.hotelhub.pricing.Pricing.PricingService;
import com.hotelhub.pricing.Pricing.RefundPolicy;
import com.hotelhub.rooms.Housekeeping.ReportService;
import com.thirdparty.GlobalPayGateway;
import com.thirdparty.PayFastClient;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Collection;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

public final class Payments {
    private Payments() { }

    public interface PaymentGateway {
        /** @return transaction id. Declined -> PaymentDeclinedException. */
        String charge(Money amount, String reference);
        void refund(String transactionId, Money amount);
        String name();
    }

    public static class PayFastAdapter implements PaymentGateway {
        private static final String CURRENCY = "ILS";
        private static final Map<Integer, String> ERRORS = Map.of(
                402, "invalid amount",
                451, "amount is above the PayFast limit (5,000.00)");

        private final PayFastClient client;
        private final String merchantKey;
        private final AtomicLong counter = new AtomicLong();

        public PayFastAdapter(PayFastClient client, String merchantKey) {
            this.client = client;
            this.merchantKey = merchantKey;
        }

        @Override
        public String charge(Money amount, String reference) {
            check(client.makeTxn(merchantKey, toCents(amount), CURRENCY), "Payment declined");
            return "PF-" + counter.incrementAndGet();    // PayFast gives no id, so we create one
        }

        @Override
        public void refund(String transactionId, Money amount) {
            check(client.reverseTxn(merchantKey, toCents(amount)), "Refund rejected");
        }

        @Override public String name() { return "PayFast"; }

        private void check(int code, String prefix) {
            if (code != 0) {
                throw new PaymentDeclinedException(
                        prefix + " by PayFast: " + ERRORS.getOrDefault(code, "unknown error"));
            }
        }

        private long toCents(Money amount) {
            return amount.amount().movePointRight(2).longValueExact();
        }
    }

    public static class GlobalPayAdapter implements PaymentGateway {
        private static final String CURRENCY = "ILS";
        private final GlobalPayGateway gateway;
        private final String apiToken;
        public GlobalPayAdapter(GlobalPayGateway gateway, String apiToken) {
            this.gateway = gateway;
            this.apiToken = apiToken;
        }

        @Override
        public String charge(Money amount, String reference) {
            try {
                return gateway.charge(apiToken, amount.amount(), CURRENCY, reference);
            } catch (GlobalPayGateway.GlobalPayException e) {
                throw new PaymentDeclinedException(
                        "Payment declined by GlobalPay: amount " + amount
                        + " is above its limit (3,000.00) or invalid");
            }
        }

        @Override
        public void refund(String transactionId, Money amount) {
            try {
                gateway.refund(apiToken, transactionId, amount.amount());
            } catch (GlobalPayGateway.GlobalPayException e) {
                throw new PaymentDeclinedException("Refund rejected by GlobalPay for " + transactionId);
            }
        }
        @Override public String name() { return "GlobalPay"; }
    }

    public static class Payment {
        private final String transactionId;
        private final Money amount;
        private final PaymentGateway gateway;
        private Money refunded = Money.ZERO;

        public Payment(String transactionId, Money amount, PaymentGateway gateway) {
            this.transactionId = transactionId;
            this.amount = amount;
            this.gateway = gateway;
        }

        public String transactionId() { return transactionId; }
        public Money amount() { return amount; }
        public PaymentGateway gateway() { return gateway; }
        public Money refunded() { return refunded; }
        public boolean isRefunded() { return refunded.isPositive(); }
        void markRefunded(Money value) { this.refunded = value; }
    }

    public static class PaymentService {
        private final Map<String, PaymentGateway> gateways;
        private final Map<MembershipLevel, RefundPolicy> refundPolicies;
        private final Clock clock;
        private PaymentGateway active;

        public PaymentService(Map<String, PaymentGateway> gateways, String initialProvider,
                              Map<MembershipLevel, RefundPolicy> refundPolicies, Clock clock) {
            this.gateways = Map.copyOf(gateways);
            this.refundPolicies = Map.copyOf(refundPolicies);
            this.clock = clock;
            switchProvider(initialProvider);
        }

        public void switchProvider(String key) {
            PaymentGateway gateway = gateways.get(key.toUpperCase());
            if (gateway == null) {
                throw new IllegalArgumentException("Unknown payment provider: " + key);
            }
            this.active = gateway;
        }

        public Set<String> providers() { return gateways.keySet(); }
        public PaymentGateway activeProvider() { return active; }
        public Payment pay(Money amount, String reference) {
            String txId = active.charge(amount, reference);
            return new Payment(txId, amount, active);
        }

        public Money refund(Payment payment, MembershipLevel level, LocalDate checkIn) {
            RefundPolicy policy = refundPolicies.get(level);
            Money value = policy.refundFor(payment.amount(), checkIn, LocalDate.now(clock));
            if (value.isPositive()) {
                payment.gateway().refund(payment.transactionId(), value);
            }
            payment.markRefunded(value);
            return value;
        }
    }

    public static class RevenueCalculator {
        private static final Set<BookingStatus> COUNTED =
                EnumSet.of(BookingStatus.CONFIRMED, BookingStatus.CHECKED_IN, BookingStatus.CHECKED_OUT);

        public Money revenueFor(YearMonth month, Collection<Booking> bookings) {
            Money totals = Money.ZERO;
            Money refunds = Money.ZERO;
            for (Booking b : bookings) {
                if (!YearMonth.from(b.dateRange().checkIn()).equals(month)) continue;
                if (COUNTED.contains(b.status())) {
                    totals = totals.plus(b.total());
                }
                refunds = refunds.plus(b.payment().map(Payment::refunded).orElse(Money.ZERO));
            }
            return totals.minus(refunds);
        }
    }

    public static class EmailNotificationListener implements BookingEventListener {
        @Override
        public void onEvent(BookingEventType type, Booking booking) {
            System.out.println("[EMAIL] to " + booking.guest().email()
                    + ": booking " + booking.id() + " is now " + type);
        }
    }

    public static class SmsNotificationListener implements BookingEventListener {
        @Override
        public void onEvent(BookingEventType type, Booking booking) {
            booking.guest().phone().ifPresent(phone ->
                    System.out.println("[SMS] to " + phone + ": booking " + booking.id() + " is now " + type));
        }
    }

    public static class ManagerMenu {
        private final Scanner in;
        private final PricingService pricingService;
        private final List<PricingPolicy> policies;
        private final PaymentService paymentService;
        private final ReportService reportService;

        public ManagerMenu(Scanner in, PricingService pricingService, List<PricingPolicy> policies,
                           PaymentService paymentService, ReportService reportService) {
            this.in = in;
            this.pricingService = pricingService;
            this.policies = List.copyOf(policies);
            this.paymentService = paymentService;
            this.reportService = reportService;
        }

        public void show() {
            Map<String, Runnable> actions = new LinkedHashMap<>();
            actions.put("1", this::switchPolicy);
            actions.put("2", this::switchProvider);
            actions.put("3", this::monthlyReport);
            while (true) {
                System.out.println("\n--- Manager ---");
                System.out.println("Pricing policy: " + pricingService.activePolicy().name()
                        + " | Payment provider: " + paymentService.activeProvider().name());
                System.out.println("1) Switch pricing policy");
                System.out.println("2) Switch payment provider");
                System.out.println("3) Monthly report");
                System.out.println("0) Back");
                String choice = in.nextLine().trim();
                if (choice.equals("0")) return;
                try {
                    actions.getOrDefault(choice, () -> System.out.println("Unknown option")).run();
                } catch (RuntimeException e) {
                    System.out.println("Error: " + e.getMessage());
                }
            }
        }

        private void switchPolicy() {
            for (int i = 0; i < policies.size(); i++) {
                System.out.println((i + 1) + ") " + policies.get(i).name());
            }
            int index = Integer.parseInt(in.nextLine().trim()) - 1;
            pricingService.setPolicy(policies.get(index));
            System.out.println("Active policy: " + pricingService.activePolicy().name());
        }

        private void switchProvider() {
            System.out.println("Providers: " + paymentService.providers());
            paymentService.switchProvider(in.nextLine().trim());
            System.out.println("Active provider: " + paymentService.activeProvider().name());
        }

        private void monthlyReport() {
            System.out.print("Month (yyyy-MM): ");
            reportService.printMonthlyReport(YearMonth.parse(in.nextLine().trim()));
        }
    }
}