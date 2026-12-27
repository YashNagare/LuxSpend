package com.luxspend.backend.category.dto;

import java.time.Instant;
import java.util.UUID;

import com.luxspend.backend.category.CategoryType;

public record CategoryResponse(
        UUID id,
        String name,
        CategoryType type,
        UUID parentId,
        Instant createdAt,
        Instant archivedAt
) {
}
