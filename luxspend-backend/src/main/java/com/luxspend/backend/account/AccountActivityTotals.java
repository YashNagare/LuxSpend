package com.luxspend.backend.account;

import java.math.BigDecimal;
import java.util.UUID;

public interface AccountActivityTotals {

    UUID getAccountId();

    BigDecimal getAmount();

    LedgerDirection getDirection();
}
