package com.luxspend.backend.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import com.luxspend.backend.support.dto.CreateSupportTicketRequest;
import com.luxspend.backend.user.AppUser;
import com.luxspend.backend.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class SupportTicketServiceTest {

    @Test
    void ticketReadDoesNotExposeAnotherUsersTicket() {
        SupportTicketRepository repository = mock(SupportTicketRepository.class);
        UUID ticketId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        when(repository.findByIdAndUser_Id(ticketId, userId)).thenReturn(Optional.empty());
        SupportTicketService service = new SupportTicketService(repository, mock(UserRepository.class));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.get(userId, ticketId)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(repository).findByIdAndUser_Id(ticketId, userId);
    }

    @Test
    void createdTicketIsOwnedByAuthenticatedUserAndStartsOpen() {
        SupportTicketRepository repository = mock(SupportTicketRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        when(userRepository.findById(owner.getId())).thenReturn(Optional.of(owner));
        when(repository.saveAndFlush(org.mockito.ArgumentMatchers.any(SupportTicket.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        SupportTicketService service = new SupportTicketService(repository, userRepository);

        var response = service.create(owner.getId(), new CreateSupportTicketRequest("  Help  ", "  Details  "));

        assertEquals("Help", response.subject());
        assertEquals("Details", response.message());
        assertEquals(SupportTicketStatus.OPEN, response.status());
    }
}
