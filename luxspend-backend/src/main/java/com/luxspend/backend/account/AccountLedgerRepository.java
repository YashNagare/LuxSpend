package com.luxspend.backend.account;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccountLedgerRepository extends JpaRepository<AccountLedgerEntry, UUID> {

    Optional<AccountLedgerEntry> findByTransaction_IdAndUser_Id(UUID transactionId, UUID userId);

    List<AccountLedgerEntry> findAllByTransfer_IdAndUser_Id(UUID transferId, UUID userId);

    boolean existsByAccount_IdAndUser_Id(UUID accountId, UUID userId);

    @Query("""
            select entry.account.id as accountId, entry.direction as direction, sum(entry.amount) as amount
            from AccountLedgerEntry entry
            where entry.user.id = :userId and entry.archivedAt is null
            group by entry.account.id, entry.direction
            """)
    List<AccountActivityTotals> findAccountActivityTotals(@Param("userId") UUID userId);
}
