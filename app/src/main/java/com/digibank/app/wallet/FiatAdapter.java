package com.digibank.app.wallet;

import java.math.BigDecimal;

/** ADAPTEE wrapper - Fiat (Turkish lira). Sandboxed: this package has NO dependency on command/security/net packages. */
public class FiatAdapter implements WalletProvider {
    @Override public String code() { return "TRY"; }
    @Override public BigDecimal rateToTry() { return new BigDecimal("1"); }
    @Override public boolean authorize(BigDecimal amount) { return amount.signum() > 0; }
}
