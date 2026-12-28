package com.luxspend.backend.transaction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.UUID;

import com.luxspend.backend.transaction.dto.PageResponse;
import com.luxspend.backend.transaction.dto.TransactionResponse;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;

class TransactionControllerTest {

    private static final UUID USER_ID = UUID.randomUUID();
    private static final Jwt JWT = Jwt.withTokenValue("access-token")
            .header("alg", "none")
            .subject(USER_ID.toString())
            .build();

    @Test
    void listPassesFiltersAndValidatedPaginationToService() {
        TransactionService service = mock(TransactionService.class);
        TransactionController controller = new TransactionController(service);
        LocalDate from = LocalDate.of(2026, 1, 1);
        LocalDate to = LocalDate.of(2026, 1, 31);

        controller.list(
                JWT, TransactionType.EXPENSE, from, to, null, null, PaymentMode.UPI,
                "rent", null, null, 1, 25, "amount,asc"
        );

        verify(service).list(eq(USER_ID), eq(new TransactionFilter(
                TransactionType.EXPENSE, from, to, null, null, PaymentMode.UPI, "rent", null, null
        )), any(Pageable.class));
    }

    @Test
    void listRejectsInvalidPageSizeAndSort() {
        TransactionController controller = new TransactionController(mock(TransactionService.class));

        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(
                ResponseStatusException.class,
                () -> controller.list(JWT, null, null, null, null, null, null, null, null, null, -1, 20, "id")
        ).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(
                ResponseStatusException.class,
                () -> controller.list(JWT, null, null, null, null, null, null, null, null, null, 0, 101, "id")
        ).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(
                ResponseStatusException.class,
                () -> controller.list(JWT, null, null, null, null, null, null, null, null, null, 0, 20, "id,sideways")
        ).getStatusCode());
    }

    @Test
    void getUpdateAndArchiveUseAuthenticatedUserId() {
        TransactionService service = mock(TransactionService.class);
        TransactionController controller = new TransactionController(service);
        UUID transactionId = UUID.randomUUID();
        TransactionResponse response = mock(TransactionResponse.class);
        when(service.get(USER_ID, transactionId)).thenReturn(response);
        when(service.update(eq(USER_ID), eq(transactionId), any())).thenReturn(response);

        assertEquals(response, controller.get(JWT, transactionId));
        assertEquals(response, controller.update(JWT, transactionId, null));
        assertEquals(HttpStatus.NO_CONTENT, controller.archive(JWT, transactionId).getStatusCode());
        verify(service).archive(USER_ID, transactionId);
    }

    @Test
    void exportValidatesFiltersBeforeReturningStreamingResponse() {
        TransactionService service = mock(TransactionService.class);
        TransactionController controller = new TransactionController(service);

        var response = controller.exportCsv(
                JWT, null, null, null, null, null, null, null, null, null, "createdAt"
        );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("text/csv;charset=UTF-8", response.getHeaders().getContentType().toString());
        verify(service).validateCsvExport(any(TransactionFilter.class), any(Sort.class));
    }
}
