package com.luxspend.backend.subscription.dto;

import com.luxspend.backend.subscription.SubscriptionStatus;
import jakarta.validation.constraints.NotNull;

public record SubscriptionStatusRequest(@NotNull SubscriptionStatus status) {
}
