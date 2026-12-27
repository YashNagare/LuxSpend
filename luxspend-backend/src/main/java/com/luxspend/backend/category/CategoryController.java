package com.luxspend.backend.category;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import com.luxspend.backend.category.dto.CategoryResponse;
import com.luxspend.backend.category.dto.CreateCategoryRequest;
import com.luxspend.backend.category.dto.UpdateCategoryRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/categories")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    public List<CategoryResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "false") boolean includeArchived
    ) {
        return categoryService.list(userId(jwt), includeArchived);
    }

    @GetMapping("/{categoryId}")
    public CategoryResponse get(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID categoryId
    ) {
        return categoryService.get(userId(jwt), categoryId);
    }

    @PostMapping
    public ResponseEntity<CategoryResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateCategoryRequest request
    ) {
        CategoryResponse category = categoryService.create(userId(jwt), request);
        return ResponseEntity.created(URI.create("/api/v1/categories/" + category.id())).body(category);
    }

    @PutMapping("/{categoryId}")
    public CategoryResponse update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID categoryId,
            @Valid @RequestBody UpdateCategoryRequest request
    ) {
        return categoryService.update(userId(jwt), categoryId, request);
    }

    @DeleteMapping("/{categoryId}")
    public ResponseEntity<Void> archive(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID categoryId
    ) {
        categoryService.archive(userId(jwt), categoryId);
        return ResponseEntity.noContent().build();
    }

    private static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
