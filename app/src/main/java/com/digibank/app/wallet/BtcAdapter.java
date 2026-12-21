package com.digibank.app.wallet;

import java.math.BigDecimal;

/** ADAPTEE wrapper - Crypto: Bitcoin. Sandboxed: this package has NO dependency on command/security/net packages. */
public class BtcAdapter implements WalletProvider {
    @Override public String code() { return "BTC"; }
    @Override public BigDecimal rateToTry() { return new BigDecimal("3500000"); }
    @Override public boolean authorize(BigDecimal amount) { return amount.signum() > 0; }
}
