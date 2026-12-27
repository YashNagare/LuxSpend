package com.luxspend.backend.category;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.luxspend.backend.user.AppUser;
import com.luxspend.backend.user.UserRepository;
import com.luxspend.backend.transaction.TransactionRepository;
import com.luxspend.backend.category.dto.CreateCategoryRequest;
import com.luxspend.backend.category.dto.UpdateCategoryRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class CategoryServiceTest {

    @Test
    void archivingAParentArchivesAllDescendants() {
        CategoryRepository categoryRepository = mock(CategoryRepository.class);
        TransactionRepository transactionRepository = mock(TransactionRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        CategoryService service = new CategoryService(categoryRepository, transactionRepository, userRepository);
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        Category root = new Category(owner, "Home", CategoryType.EXPENSE, null);
        Category child = new Category(owner, "Utilities", CategoryType.EXPENSE, root);
        Category grandchild = new Category(owner, "Electricity", CategoryType.EXPENSE, child);
        when(categoryRepository.findByIdAndUser_Id(root.getId(), owner.getId())).thenReturn(Optional.of(root));
        when(categoryRepository.findAllByUser_IdOrderByTypeAscNameAsc(owner.getId()))
                .thenReturn(List.of(root, child, grandchild));

        service.archive(owner.getId(), root.getId());

        assertNotNull(root.getArchivedAt());
        assertNotNull(child.getArchivedAt());
        assertNotNull(grandchild.getArchivedAt());
        verify(categoryRepository).saveAll(anyList());
    }

    @Test
    void categoryTypeCannotChangeAfterTransactionsUseIt() {
        CategoryRepository categoryRepository = mock(CategoryRepository.class);
        TransactionRepository transactionRepository = mock(TransactionRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        CategoryService service = new CategoryService(categoryRepository, transactionRepository, userRepository);
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        Category category = new Category(owner, "Food", CategoryType.EXPENSE, null);
        when(categoryRepository.findByIdAndUser_Id(category.getId(), owner.getId()))
                .thenReturn(Optional.of(category));
        when(transactionRepository.existsByCategory_IdAndUser_Id(category.getId(), owner.getId()))
                .thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.update(
                        owner.getId(),
                        category.getId(),
                        new UpdateCategoryRequest(
                                "Food",
                                CategoryType.INCOME,
                                null
                        )
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
    }

    @Test
    void createsSubcategoryUnderAnOwnedParentOfTheSameType() {
        CategoryRepository categoryRepository = mock(CategoryRepository.class);
        TransactionRepository transactionRepository = mock(TransactionRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        CategoryService service = new CategoryService(categoryRepository, transactionRepository, userRepository);
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        Category parent = new Category(owner, "Food", CategoryType.EXPENSE, null);
        when(userRepository.findById(owner.getId())).thenReturn(Optional.of(owner));
        when(categoryRepository.findByIdAndUser_Id(parent.getId(), owner.getId())).thenReturn(Optional.of(parent));
        when(categoryRepository.saveAndFlush(any(Category.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.create(
                owner.getId(),
                new CreateCategoryRequest("Dining", CategoryType.EXPENSE, parent.getId())
        );

        assertEquals("Dining", response.name());
        assertEquals(parent.getId(), response.parentId());
    }

    @Test
    void rejectsSubcategoryWithDifferentTypeFromParent() {
        CategoryRepository categoryRepository = mock(CategoryRepository.class);
        TransactionRepository transactionRepository = mock(TransactionRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        CategoryService service = new CategoryService(categoryRepository, transactionRepository, userRepository);
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        Category parent = new Category(owner, "Salary", CategoryType.INCOME, null);
        when(userRepository.findById(owner.getId())).thenReturn(Optional.of(owner));
        when(categoryRepository.findByIdAndUser_Id(parent.getId(), owner.getId())).thenReturn(Optional.of(parent));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.create(
                        owner.getId(),
                        new CreateCategoryRequest("Bonus", CategoryType.EXPENSE, parent.getId())
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(categoryRepository, never()).saveAndFlush(any(Category.class));
    }

    @Test
    void cannotUseAnotherUsersCategoryAsParent() {
        CategoryRepository categoryRepository = mock(CategoryRepository.class);
        TransactionRepository transactionRepository = mock(TransactionRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        CategoryService service = new CategoryService(categoryRepository, transactionRepository, userRepository);
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        UUID foreignParentId = UUID.randomUUID();
        when(userRepository.findById(owner.getId())).thenReturn(Optional.of(owner));
        when(categoryRepository.findByIdAndUser_Id(foreignParentId, owner.getId())).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.create(
                        owner.getId(),
                        new CreateCategoryRequest("Hidden child", CategoryType.EXPENSE, foreignParentId)
                )
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(categoryRepository, never()).saveAndFlush(any(Category.class));
    }
}
