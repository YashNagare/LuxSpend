package com.luxspend.backend.category;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import com.luxspend.backend.user.AppUser;
import com.luxspend.backend.user.UserRepository;
import com.luxspend.backend.transaction.TransactionRepository;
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
}
