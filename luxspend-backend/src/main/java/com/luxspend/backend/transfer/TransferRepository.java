package com.luxspend.backend.transfer;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransferRepository extends JpaRepository<Transfer, UUID> {

    Optional<Transfer> findByIdAndUser_IdAndArchivedAtIsNull(UUID transferId, UUID userId);

    Optional<Transfer> findByIdAndUser_Id(UUID transferId, UUID userId);

    Page<Transfer> findAllByUser_IdAndArchivedAtIsNull(UUID userId, Pageable pageable);

    List<Transfer> findTop5ByUser_IdAndArchivedAtIsNullOrderByTransferDateDescCreatedAtDesc(UUID userId);
}
