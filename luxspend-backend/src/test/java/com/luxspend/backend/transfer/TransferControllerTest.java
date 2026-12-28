package com.luxspend.backend.transfer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.UUID;

import com.luxspend.backend.transfer.dto.TransferResponse;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;

class TransferControllerTest {

    private static final UUID USER_ID = UUID.randomUUID();
    private static final Jwt JWT = Jwt.withTokenValue("access-token")
            .header("alg", "none")
            .subject(USER_ID.toString())
            .build();

    @Test
    void listUsesAuthenticatedUserAndRequestedSort() {
        TransferService service = mock(TransferService.class);
        TransferController controller = new TransferController(service);

        controller.list(JWT, 2, 10, "amount,asc");

        verify(service).list(eq(USER_ID), any(Pageable.class));
    }

    @Test
    void listRejectsInvalidPagingAndSortDirection() {
        TransferController controller = new TransferController(mock(TransferService.class));

        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(
                ResponseStatusException.class,
                () -> controller.list(JWT, -1, 20, "amount")
        ).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(
                ResponseStatusException.class,
                () -> controller.list(JWT, 0, 101, "amount")
        ).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(
                ResponseStatusException.class,
                () -> controller.list(JWT, 0, 20, "amount,invalid")
        ).getStatusCode());
    }

    @Test
    void getUpdateAndArchiveDelegateWithOwnerScope() {
        TransferService service = mock(TransferService.class);
        TransferController controller = new TransferController(service);
        UUID transferId = UUID.randomUUID();
        TransferResponse response = mock(TransferResponse.class);
        when(service.get(USER_ID, transferId)).thenReturn(response);
        when(service.update(eq(USER_ID), eq(transferId), any())).thenReturn(response);

        assertEquals(response, controller.get(JWT, transferId));
        assertEquals(response, controller.update(JWT, transferId, null));
        assertEquals(HttpStatus.NO_CONTENT, controller.archive(JWT, transferId).getStatusCode());
        verify(service).archive(USER_ID, transferId);
    }
}
