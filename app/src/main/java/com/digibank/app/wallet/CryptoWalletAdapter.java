package com.digibank.app.wallet;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * ADAPTER facade: normalises BTC/USDT/TRY/USD into a TRY receipt.
 * ZERO-TRUST: a Receipt is only data. It carries no credentials and no reference to any city actuator;
 * the CityController decides server-side whether the payment settled, so a compromised or mocked
 * wallet can never unlock a charger by itself.
 */
public class CryptoWalletAdapter {
    public static final class Receipt {
        public final boolean success; public final String amountTry; public final String ref;
        Receipt(boolean s, String a, String r) { success = s; amountTry = a; ref = r; }
    }

    private final Map<String, WalletProvider> providers = new LinkedHashMap<>();

    public CryptoWalletAdapter() {
        register(new FiatAdapter()); register(new UsdAdapter()); register(new UsdtAdapter()); register(new BtcAdapter());
    }
    public void register(WalletProvider p) { providers.put(p.code(), p); }
    public String[] currencies() { return providers.keySet().toArray(new String[0]); }

    /** @param amount amount in the chosen currency (e.g. 2 USDT) */
    public Receipt charge(String code, BigDecimal amount) {
        WalletProvider p = providers.get(code);
        if (p == null || !p.authorize(amount)) return new Receipt(false, "0.00", "-");
        BigDecimal tryAmt = amount.multiply(p.rateToTry()).setScale(2, RoundingMode.HALF_UP);
        return new Receipt(true, tryAmt.toPlainString(), "tx-" + UUID.randomUUID().toString().substring(0, 8));
    }
}
