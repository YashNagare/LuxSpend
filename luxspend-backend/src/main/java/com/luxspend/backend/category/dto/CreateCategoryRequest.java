package com.luxspend.backend.category.dto;

import java.util.UUID;

import com.luxspend.backend.category.CategoryType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateCategoryRequest(
        @NotBlank @Size(max = 100) String name,
        @NotNull CategoryType type,
        UUID parentId
) {
}
