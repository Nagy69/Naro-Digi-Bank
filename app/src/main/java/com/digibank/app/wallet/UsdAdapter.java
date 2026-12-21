package com.digibank.app.wallet;

import java.math.BigDecimal;

/** ADAPTEE wrapper - Fiat (US dollar). Sandboxed: this package has NO dependency on command/security/net packages. */
public class UsdAdapter implements WalletProvider {
    @Override public String code() { return "USD"; }
    @Override public BigDecimal rateToTry() { return new BigDecimal("35.00"); }
    @Override public boolean authorize(BigDecimal amount) { return amount.signum() > 0; }
}
