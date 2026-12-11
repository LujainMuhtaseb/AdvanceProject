package com.thirdparty;

public class PayFastClient {
    public int makeTxn(String merchantKey, long amountInCents, String currencyIso) {
        if (amountInCents <= 0) return 402;
        if (amountInCents > 500_000) return 451;
        System.out.println("[PayFast] charged " + amountInCents + " cents " + currencyIso);
        return 0;
    }

    public int reverseTxn(String merchantKey, long amountInCents) {
        if (amountInCents <= 0) return 402;
        System.out.println("[PayFast] refunded " + amountInCents + " cents");
        return 0;
    }
}
