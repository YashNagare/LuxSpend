package com.luxspend.backend.card;

import java.util.Optional;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CardRepository extends JpaRepository<Card, UUID> {

    Page<Card> findAllByUser_IdAndArchivedAtIsNull(UUID userId, Pageable pageable);

    Page<Card> findAllByUser_Id(UUID userId, Pageable pageable);

    Optional<Card> findByIdAndUser_Id(UUID cardId, UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select card
            from Card card
            where card.id = :cardId
              and card.user.id = :userId
              and card.archivedAt is null
            """)
    Optional<Card> findActiveByIdAndUserIdForUpdate(
            @Param("cardId") UUID cardId,
            @Param("userId") UUID userId
    );

    @Query("""
            select card.id as id, card.user.id as userId
            from Card card
            where card.cardType = :cardType
              and card.archivedAt is null
            """)
    List<ReminderCandidate> findActiveCreditCardReminderCandidates(@Param("cardType") CardType cardType);

    interface ReminderCandidate {
        UUID getId();

        UUID getUserId();
    }
}
