package com.luxspend.backend.support;

import java.util.UUID;

import com.luxspend.backend.support.dto.CreateSupportTicketRequest;
import com.luxspend.backend.support.dto.SupportTicketResponse;
import com.luxspend.backend.transaction.dto.PageResponse;
import com.luxspend.backend.user.AppUser;
import com.luxspend.backend.user.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SupportTicketService {

    private final SupportTicketRepository ticketRepository;
    private final UserRepository userRepository;

    public SupportTicketService(SupportTicketRepository ticketRepository, UserRepository userRepository) {
        this.ticketRepository = ticketRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<SupportTicketResponse> list(UUID userId, Pageable pageable) {
        validatePageable(pageable);
        Page<SupportTicket> page = ticketRepository.findAllByUser_Id(userId, pageable);
        return new PageResponse<>(
                page.getContent().stream().map(SupportTicketService::toResponse).toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public SupportTicketResponse get(UUID userId, UUID ticketId) {
        return ticketRepository.findByIdAndUser_Id(ticketId, userId)
                .map(SupportTicketService::toResponse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Support ticket not found."));
    }

    @Transactional
    public SupportTicketResponse create(UUID userId, CreateSupportTicketRequest request) {
        AppUser user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        SupportTicket ticket = ticketRepository.saveAndFlush(new SupportTicket(
                user,
                request.subject().trim(),
                request.message().trim()
        ));
        return toResponse(ticket);
    }

    @Transactional
    public void close(UUID userId, UUID ticketId) {
        SupportTicket ticket = ticketRepository.findByIdAndUser_Id(ticketId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Support ticket not found."));
        ticket.close();
    }

    private static SupportTicketResponse toResponse(SupportTicket ticket) {
        return new SupportTicketResponse(
                ticket.getId(),
                ticket.getSubject(),
                ticket.getMessage(),
                ticket.getStatus(),
                ticket.getCreatedAt(),
                ticket.getUpdatedAt()
        );
    }

    private static void validatePageable(Pageable pageable) {
        if (pageable.getPageNumber() < 0 || pageable.getPageSize() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page size must not exceed 100.");
        }
        if (pageable.getSort().isSorted()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Support tickets use fixed date ordering.");
        }
    }
}
