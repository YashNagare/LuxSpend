package com.luxspend.backend.category;

import java.util.List;

import com.luxspend.backend.user.AppUser;
import org.springframework.stereotype.Component;

@Component
public class DefaultCategoryInitializer {

    private final CategoryRepository categoryRepository;

    public DefaultCategoryInitializer(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    public void initializeFor(AppUser user) {
        categoryRepository.saveAll(List.of(
                new Category(user, "Food & Grocery", CategoryType.EXPENSE, null),
                new Category(user, "Shopping", CategoryType.EXPENSE, null),
                new Category(user, "Travel", CategoryType.EXPENSE, null),
                new Category(user, "Bills & Subscriptions", CategoryType.EXPENSE, null),
                new Category(user, "Miscellaneous", CategoryType.EXPENSE, null),
                new Category(user, "Salary", CategoryType.INCOME, null),
                new Category(user, "Other Income", CategoryType.INCOME, null)
        ));
    }
}
