package com.luxspend.backend.support;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SupportTicketRepository extends JpaRepository<SupportTicket, UUID> {

    Page<SupportTicket> findAllByUser_Id(UUID userId, Pageable pageable);

    Optional<SupportTicket> findByIdAndUser_Id(UUID ticketId, UUID userId);
}
