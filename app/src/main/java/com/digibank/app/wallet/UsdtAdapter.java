package com.digibank.app.wallet;

import java.math.BigDecimal;

/** ADAPTEE wrapper - Crypto: Tether USD stablecoin. Sandboxed: this package has NO dependency on command/security/net packages. */
public class UsdtAdapter implements WalletProvider {
    @Override public String code() { return "USDT"; }
    @Override public BigDecimal rateToTry() { return new BigDecimal("35.00"); }
    @Override public boolean authorize(BigDecimal amount) { return amount.signum() > 0; }
}
