package com.thirdparty;
import java.math.BigDecimal;

public class GlobalPayGateway {
    public static class GlobalPayException extends Exception {
        public GlobalPayException(String msg) { super(msg); }
    }
    private static final BigDecimal LIMIT = new BigDecimal("3000.00");
    public String charge(String apiToken, BigDecimal amount, String currency, String reference)
            throws GlobalPayException {
        if (amount.signum() <= 0) throw new GlobalPayException("DECLINED: invalid amount");
        if (amount.compareTo(LIMIT) > 0) throw new GlobalPayException("DECLINED: over limit");
        System.out.println("[GlobalPay] " + reference + ": charged " + amount + " " + currency);
        return "GP-" + System.nanoTime();          // transaction id
    }
    public void refund(String apiToken, String transactionId, BigDecimal amount)
            throws GlobalPayException {
        if (amount.signum() <= 0) throw new GlobalPayException("REFUND REJECTED: invalid amount");
        System.out.println("[GlobalPay] refunded " + amount + " for " + transactionId);
    }
}
