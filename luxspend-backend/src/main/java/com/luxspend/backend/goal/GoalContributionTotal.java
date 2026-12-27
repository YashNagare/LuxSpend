package com.luxspend.backend.goal;

import java.math.BigDecimal;
import java.util.UUID;

public interface GoalContributionTotal {

    UUID getGoalId();

    BigDecimal getSavedAmount();
}
