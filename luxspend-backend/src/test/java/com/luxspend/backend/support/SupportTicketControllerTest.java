package com.luxspend.backend.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.UUID;

import com.luxspend.backend.support.dto.SupportTicketResponse;
import com.luxspend.backend.transaction.dto.PageResponse;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;

class SupportTicketControllerTest {

    private static final UUID USER_ID = UUID.randomUUID();
    private static final Jwt JWT = Jwt.withTokenValue("access-token")
            .header("alg", "none")
            .subject(USER_ID.toString())
            .build();

    @Test
    void supportTicketEndpointsDelegateWithAuthenticatedOwner() {
        SupportTicketService service = mock(SupportTicketService.class);
        SupportTicketController controller = new SupportTicketController(service);
        UUID ticketId = UUID.randomUUID();
        SupportTicketResponse response = mock(SupportTicketResponse.class);
        when(response.id()).thenReturn(ticketId);
        when(service.list(eq(USER_ID), org.mockito.ArgumentMatchers.any())).thenReturn(mock(PageResponse.class));
        when(service.get(USER_ID, ticketId)).thenReturn(response);
        when(service.create(eq(USER_ID), any())).thenReturn(response);

        controller.list(JWT, 0, 20);
        assertEquals(response, controller.get(JWT, ticketId));
        assertEquals(HttpStatus.CREATED, controller.create(JWT, null).getStatusCode());
        assertEquals(HttpStatus.NO_CONTENT, controller.close(JWT, ticketId).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(
                ResponseStatusException.class,
                () -> controller.list(JWT, -1, 20)
        ).getStatusCode());
        verify(service).close(USER_ID, ticketId);
    }
}
