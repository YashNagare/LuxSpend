package com.luxspend.backend.category;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<Category, UUID> {

    List<Category> findAllByUser_IdAndArchivedAtIsNullOrderByTypeAscNameAsc(UUID userId);

    List<Category> findAllByUser_IdOrderByTypeAscNameAsc(UUID userId);

    Optional<Category> findByIdAndUser_Id(UUID categoryId, UUID userId);

    boolean existsByUser_IdAndParent_Id(UUID userId, UUID parentId);
}
