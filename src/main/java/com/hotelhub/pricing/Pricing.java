package com.hotelhub.pricing;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.Month;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

public final class Pricing {
    private Pricing() { }
    public static final class Money implements Comparable<Money> {
        public static final Money ZERO = new Money(BigDecimal.ZERO);
        private final BigDecimal amount;
        private Money(BigDecimal amount) {
            this.amount = amount.setScale(2, RoundingMode.HALF_UP);
        }

        public static Money of(BigDecimal amount) {
            return new Money(Objects.requireNonNull(amount, "amount"));
        }

        public static Money of(String amount) {
            return new Money(new BigDecimal(amount));
        }

        public static Money of(long amount) {
            return new Money(BigDecimal.valueOf(amount));
        }

        public BigDecimal amount() { return amount; }
        public Money plus(Money other) { return new Money(amount.add(other.amount)); }
        public Money minus(Money other) { return new Money(amount.subtract(other.amount)); }
        public Money times(int factor) { return new Money(amount.multiply(BigDecimal.valueOf(factor))); }
        public Money times(BigDecimal factor) { return new Money(amount.multiply(factor)); }
        public boolean isPositive() { return amount.signum() > 0; }
        public boolean isGreaterThan(Money other) { return compareTo(other) > 0; }

        @Override public int compareTo(Money other) { return amount.compareTo(other.amount); }

        @Override public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            return amount.compareTo(((Money) o).amount) == 0;
        }

        @Override public int hashCode() { return amount.stripTrailingZeros().hashCode(); }

        @Override public String toString() { return amount.toPlainString(); }
    }

    public record PriceRequest(Money roomCharges, int nights, LocalDate checkIn,
                               BigDecimal membershipFactor,
                               boolean extraBed, boolean airportPickup, boolean lateCheckout) {
        public PriceRequest {
            Objects.requireNonNull(roomCharges, "roomCharges");
            Objects.requireNonNull(checkIn, "checkIn");
            Objects.requireNonNull(membershipFactor, "membershipFactor");
            if (nights <= 0) throw new IllegalArgumentException("nights must be positive");
        }
    }

    public interface PriceCalculator {
        Money subtotal();
    }

    public static class BasePriceCalculator implements PriceCalculator {
        private final Money roomCharges;
        public BasePriceCalculator(Money roomCharges) { this.roomCharges = roomCharges; }

        @Override public Money subtotal() { return roomCharges; }
    }


    public abstract static class PriceCalculatorDecorator implements PriceCalculator {
        protected final PriceCalculator inner;
        protected PriceCalculatorDecorator(PriceCalculator inner) {
            this.inner = Objects.requireNonNull(inner);
        }
    }

    public static class ExtraBedDecorator extends PriceCalculatorDecorator {
        private static final Money PER_NIGHT = Money.of(15);
        private final int nights;

        public ExtraBedDecorator(PriceCalculator inner, int nights) {
            super(inner);
            this.nights = nights;
        }

        @Override public Money subtotal() { return inner.subtotal().plus(PER_NIGHT.times(nights)); }
    }

    public static class AirportPickupDecorator extends PriceCalculatorDecorator {
        private static final Money FEE = Money.of(20);
        public AirportPickupDecorator(PriceCalculator inner) { super(inner); }

        @Override public Money subtotal() { return inner.subtotal().plus(FEE); }
    }

    public static class LateCheckoutDecorator extends PriceCalculatorDecorator {
        private static final Money FEE = Money.of(25);
        public LateCheckoutDecorator(PriceCalculator inner) { super(inner); }

        @Override public Money subtotal() { return inner.subtotal().plus(FEE); }
    }

    public interface PricingPolicy {
        BigDecimal adjust(BigDecimal amount, PriceRequest request);
        String name();
    }

    public static class StandardPricingPolicy implements PricingPolicy {
        private static final BigDecimal SUMMER = new BigDecimal("1.20");
        private static final BigDecimal LONG_STAY = new BigDecimal("0.90");
        private static final int LONG_STAY_NIGHTS = 7;

        @Override
        public BigDecimal adjust(BigDecimal amount, PriceRequest r) {
            BigDecimal result = amount;
            Month month = r.checkIn().getMonth();
            if (month == Month.JULY || month == Month.AUGUST) {
                result = result.multiply(SUMMER);
            }
            if (r.nights() >= LONG_STAY_NIGHTS) {
                result = result.multiply(LONG_STAY);
            }
            return result.multiply(r.membershipFactor());
        }

        @Override public String name() { return "Standard"; }
    }

    public static class RamadanOfferPolicy implements PricingPolicy {
        private static final BigDecimal OFFER = new BigDecimal("0.85");

        @Override
        public BigDecimal adjust(BigDecimal amount, PriceRequest r) { return amount.multiply(OFFER); }

        @Override public String name() { return "Ramadan Offer"; }
    }

    public static class PricingService {
        private static final BigDecimal VAT = new BigDecimal("1.16");
        private PricingPolicy activePolicy;
        public PricingService(PricingPolicy initialPolicy) {
            this.activePolicy = Objects.requireNonNull(initialPolicy);
        }

        public void setPolicy(PricingPolicy policy) { this.activePolicy = Objects.requireNonNull(policy); }
        public PricingPolicy activePolicy() { return activePolicy; }

        public Money calculateTotal(PriceRequest request) {
            BigDecimal amount = buildCalculator(request).subtotal().amount();
            amount = activePolicy.adjust(amount, request);
            amount = amount.multiply(VAT);
            return Money.of(amount);                 
        }

        private PriceCalculator buildCalculator(PriceRequest r) {
            PriceCalculator calc = new BasePriceCalculator(r.roomCharges());
            if (r.extraBed()) calc = new ExtraBedDecorator(calc, r.nights());
            if (r.airportPickup()) calc = new AirportPickupDecorator(calc);
            if (r.lateCheckout()) calc = new LateCheckoutDecorator(calc);
            return calc;
        }
    }

    public interface RefundPolicy {
        Money refundFor(Money paid, LocalDate checkIn, LocalDate today);
    }

    public static class StandardRefundPolicy implements RefundPolicy {
        private static final BigDecimal HALF = new BigDecimal("0.50");

        @Override
        public Money refundFor(Money paid, LocalDate checkIn, LocalDate today) {
            long days = ChronoUnit.DAYS.between(today, checkIn);
            if (days >= 7) return paid;
            if (days >= 2) return paid.times(HALF);
            return Money.ZERO;
        }
    }

    public static class GoldRefundPolicy implements RefundPolicy {
        @Override
        public Money refundFor(Money paid, LocalDate checkIn, LocalDate today) { return paid; }
    }
}