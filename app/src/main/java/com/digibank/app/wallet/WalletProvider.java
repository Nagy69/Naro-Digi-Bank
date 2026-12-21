package com.digibank.app.wallet;

import java.math.BigDecimal;

/** Target interface of the ADAPTER pattern (#3): one normalised view of fiat and crypto wallets. */
public interface WalletProvider {
    String code();
    /** Mock exchange rate: 1 unit of this currency in TRY. */
    BigDecimal rateToTry();
    /** Mock authorisation of a charge in this currency. */
    boolean authorize(BigDecimal amount);
}
