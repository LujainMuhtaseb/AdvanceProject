package com.hotelhub.pricing;

/**
 * Owner: Member 3 - Money, price calculation, DECORATOR, pricing STRATEGY, refund STRATEGY.
 * Use with:  import com.hotelhub.pricing.Pricing.*;
 */
public final class Pricing {
    private Pricing() { }

    // ===================== MONEY =====================

    /** Immutable. BigDecimal, scale 2, HALF_UP. Round only at the end. */
    public static final class Money {
    }

    // ===================== DECORATOR (extras) =====================

    /** subtotal(...) = room charges + extras, no rounding. */
    public interface PriceCalculator {
    }

    /** Room charges x nights, using the Room's polymorphic charges. */
    public static class BasePriceCalculator implements PriceCalculator {
    }

    /** DECORATOR base: wraps another PriceCalculator. */
    public abstract static class PriceCalculatorDecorator implements PriceCalculator {
    }

    /** +15 per night. */
    public static class ExtraBedDecorator extends PriceCalculatorDecorator {
    }

    /** +20 once. */
    public static class AirportPickupDecorator extends PriceCalculatorDecorator {
    }

    /** +25 once. */
    public static class LateCheckoutDecorator extends PriceCalculatorDecorator {
    }

    // ===================== PRICING STRATEGY =====================

    /** STRATEGY: applies the adjustments to the subtotal (before VAT). */
    public interface PricingPolicy {
    }

    /** summer (Jul/Aug) x1.20 -> long stay (>=7 nights) x0.90 -> membership factor. */
    public static class StandardPricingPolicy implements PricingPolicy {
    }

    /** single x0.85 replaces all adjustments. */
    public static class RamadanOfferPolicy implements PricingPolicy {
    }

    /**
     * Holds the ACTIVE policy (manager switches at runtime).
     * total = round( policy(subtotal from decorator chain) x 1.16 ). Builds the chain from the extras.
     */
    public static class PricingService {
    }

    // ===================== REFUND STRATEGY =====================

    /** STRATEGY: refundFor(booking, today). */
    public interface RefundPolicy {
    }

    /** >=7 days 100%, 2-6 days 50%, <2 days 0%. */
    public static class StandardRefundPolicy implements RefundPolicy {
    }

    /** always 100%. */
    public static class GoldRefundPolicy implements RefundPolicy {
    }
}
