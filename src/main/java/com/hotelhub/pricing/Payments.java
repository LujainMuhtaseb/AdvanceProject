package com.hotelhub.pricing;

import com.hotelhub.common.Common.BookingEventListener;

/**
 * Owner: Member 3 - ADAPTER (payments), refunds, email/SMS notifications, manager menu.
 * Use with:  import com.hotelhub.pricing.Payments.*;
 */
public final class Payments {
    private Payments() { }

    // ===================== ADAPTER =====================

    /**
     * Our own interface. charge(Money, reference) returns transaction id;
     * refund(transactionId, Money). Failure -> PaymentDeclinedException. No SDK types here.
     */
    public interface PaymentGateway {
    }

    /** ADAPTER for com.thirdparty.PayFastClient (cents, codes 402/451). */
    public static class PayFastAdapter implements PaymentGateway {
    }

    /** ADAPTER for com.thirdparty.GlobalPayGateway (catch GlobalPayException, never let it leak). */
    public static class GlobalPayAdapter implements PaymentGateway {
    }

    /** Held by Booking: transactionId, amount, gateway used (refund goes through it), refundedAmount. */
    public static class Payment {
    }

    /** pay(booking) via the ACTIVE gateway (switchable, Y3); refund(booking) via RefundPolicy + same gateway. */
    public static class PaymentService {
    }

    // ===================== NOTIFICATIONS (OBSERVER) =====================

    /** Email on every booking event (console print). */
    public static class EmailNotificationListener implements BookingEventListener {
    }

    /** SMS only if the guest has a phone number (L7). */
    public static class SmsNotificationListener implements BookingEventListener {
    }

    // ===================== CONSOLE =====================

    /** Switch pricing policy, switch payment provider, monthly report (revenue part). */
    public static class ManagerMenu {
    }
}
