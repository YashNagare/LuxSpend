package com.luxspend.backend.category;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.UUID;

import com.luxspend.backend.category.dto.CategoryResponse;
import com.luxspend.backend.category.dto.CreateCategoryRequest;
import com.luxspend.backend.category.dto.UpdateCategoryRequest;
import com.luxspend.backend.transaction.TransactionRepository;
import com.luxspend.backend.user.AppUser;
import com.luxspend.backend.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;

    public CategoryService(
            CategoryRepository categoryRepository,
            TransactionRepository transactionRepository,
            UserRepository userRepository
    ) {
        this.categoryRepository = categoryRepository;
        this.transactionRepository = transactionRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> list(UUID userId, boolean includeArchived) {
        List<Category> categories = includeArchived
                ? categoryRepository.findAllByUser_IdOrderByTypeAscNameAsc(userId)
                : categoryRepository.findAllByUser_IdAndArchivedAtIsNullOrderByTypeAscNameAsc(userId);
        return categories.stream().map(CategoryService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public CategoryResponse get(UUID userId, UUID categoryId) {
        return toResponse(findOwnedCategory(userId, categoryId));
    }

    @Transactional
    public CategoryResponse create(UUID userId, CreateCategoryRequest request) {
        AppUser user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        Category parent = resolveParent(userId, request.parentId(), request.type());
        Category category = categoryRepository.saveAndFlush(new Category(
                user,
                request.name().trim(),
                request.type(),
                parent
        ));
        return toResponse(category);
    }

    @Transactional
    public CategoryResponse update(UUID userId, UUID categoryId, UpdateCategoryRequest request) {
        Category category = findOwnedCategory(userId, categoryId);
        ensureActive(category.isArchived());
        Category parent = resolveParent(userId, request.parentId(), request.type());
        ensureNoCycle(category, parent);
        ensureTypeCanChange(userId, category, request.type());
        ensureChildrenKeepType(userId, category, request.type());
        category.update(request.name().trim(), request.type(), parent);
        categoryRepository.flush();
        return toResponse(category);
    }

    @Transactional
    public void archive(UUID userId, UUID categoryId) {
        Category root = findOwnedCategory(userId, categoryId);
        if (root.isArchived()) {
            return;
        }

        List<Category> categories = categoryRepository.findAllByUser_IdOrderByTypeAscNameAsc(userId);
        Queue<Category> pending = new ArrayDeque<>();
        List<Category> toArchive = new ArrayList<>();
        pending.add(root);
        Instant now = Instant.now();
        while (!pending.isEmpty()) {
            Category current = pending.remove();
            if (current.isArchived()) {
                continue;
            }
            current.archive(now);
            toArchive.add(current);
            for (Category candidate : categories) {
                if (candidate.getParent() != null
                        && candidate.getParent().getId().equals(current.getId())
                        && !candidate.isArchived()) {
                    pending.add(candidate);
                }
            }
        }
        categoryRepository.saveAll(toArchive);
    }

    private Category resolveParent(UUID userId, UUID parentId, CategoryType type) {
        if (parentId == null) {
            return null;
        }
        Category parent = findOwnedCategory(userId, parentId);
        if (parent.isArchived()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An archived category cannot be a parent.");
        }
        if (parent.getType() != type) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Parent and child category types must match.");
        }
        return parent;
    }

    private void ensureNoCycle(Category category, Category newParent) {
        Category ancestor = newParent;
        while (ancestor != null) {
            if (ancestor.getId().equals(category.getId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A category cannot be its own ancestor.");
            }
            ancestor = ancestor.getParent();
        }
    }

    private void ensureChildrenKeepType(UUID userId, Category category, CategoryType newType) {
        if (category.getType() == newType) {
            return;
        }
        boolean hasChildren = categoryRepository.existsByUser_IdAndParent_Id(userId, category.getId());
        if (hasChildren) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A category with subcategories cannot change type."
            );
        }
    }

    private void ensureTypeCanChange(UUID userId, Category category, CategoryType newType) {
        if (category.getType() != newType
                && transactionRepository.existsByCategory_IdAndUser_Id(category.getId(), userId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A category used by transactions cannot change type."
            );
        }
    }

    private Category findOwnedCategory(UUID userId, UUID categoryId) {
        return categoryRepository.findByIdAndUser_Id(categoryId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found."));
    }

    private static void ensureActive(boolean archived) {
        if (archived) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Archived categories cannot be changed.");
        }
    }

    private static CategoryResponse toResponse(Category category) {
        return new CategoryResponse(
                category.getId(),
                category.getName(),
                category.getType(),
                category.getParent() == null ? null : category.getParent().getId(),
                category.getCreatedAt(),
                category.getArchivedAt()
        );
    }
}
