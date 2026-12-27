package com.luxspend.backend.search.dto;

import java.time.LocalDate;
import java.util.UUID;

public record SearchResult(
        String resourceType,
        UUID id,
        String title,
        String context,
        LocalDate date
) {
}
