package com.luxspend.backend.subscription.dto;

import com.luxspend.backend.transaction.dto.TransactionResponse;

public record BillPaymentResponse(BillResponse bill, TransactionResponse transaction, boolean created) {
}
