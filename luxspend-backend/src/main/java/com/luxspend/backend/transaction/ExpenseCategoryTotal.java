package com.luxspend.backend.transaction;

import java.math.BigDecimal;
import java.util.UUID;

public interface ExpenseCategoryTotal {

    UUID getCategoryId();

    String getCategoryName();

    BigDecimal getAmount();
}
