package com.luxspend.backend.account;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountRepository extends JpaRepository<Account, UUID> {

    List<Account> findAllByUser_IdAndArchivedAtIsNullOrderByNameAsc(UUID userId);

    List<Account> findAllByUser_IdOrderByNameAsc(UUID userId);

    Optional<Account> findByIdAndUser_Id(UUID accountId, UUID userId);
}
