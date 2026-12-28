package com.luxspend.backend.subscription;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.UUID;

import com.luxspend.backend.subscription.dto.BillPaymentRequest;
import com.luxspend.backend.subscription.dto.BillPaymentResponse;
import com.luxspend.backend.subscription.dto.BillResponse;
import com.luxspend.backend.subscription.dto.SubscriptionRequest;
import com.luxspend.backend.subscription.dto.SubscriptionResponse;
import com.luxspend.backend.subscription.dto.SubscriptionStatusRequest;
import com.luxspend.backend.transaction.dto.PageResponse;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;

class SubscriptionControllerTest {

    private static final UUID USER_ID = UUID.randomUUID();
    private static final Jwt JWT = Jwt.withTokenValue("access-token")
            .header("alg", "none")
            .subject(USER_ID.toString())
            .build();

    @Test
    void subscriptionEndpointsDelegateWithOwnerAndValidatePaging() {
        SubscriptionService service = mock(SubscriptionService.class);
        SubscriptionController controller = new SubscriptionController(service);
        UUID id = UUID.randomUUID();
        SubscriptionResponse response = mock(SubscriptionResponse.class);
        when(response.id()).thenReturn(id);
        when(service.listSubscriptions(eq(USER_ID), eq(true), any(Pageable.class))).thenReturn(mock(PageResponse.class));
        when(service.createSubscription(eq(USER_ID), any())).thenReturn(response);
        when(service.getSubscription(USER_ID, id)).thenReturn(response);
        when(service.updateSubscription(eq(USER_ID), eq(id), any())).thenReturn(response);
        when(service.changeStatus(eq(USER_ID), eq(id), any())).thenReturn(response);

        controller.list(JWT, true, 0, 20, "name,desc");
        assertEquals(HttpStatus.CREATED, controller.create(JWT, null).getStatusCode());
        assertEquals(response, controller.get(JWT, id));
        assertEquals(response, controller.update(JWT, id, null));
        SubscriptionStatusRequest status = mock(SubscriptionStatusRequest.class);
        when(status.status()).thenReturn(SubscriptionStatus.ACTIVE);
        assertEquals(response, controller.changeStatus(JWT, id, status));
        assertEquals(HttpStatus.NO_CONTENT, controller.archive(JWT, id).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(
                ResponseStatusException.class,
                () -> controller.list(JWT, false, -1, 20, "name")
        ).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(
                ResponseStatusException.class,
                () -> controller.list(JWT, false, 0, 20, "name,sideways")
        ).getStatusCode());
        verify(service).archiveSubscription(USER_ID, id);
    }

    @Test
    void billEndpointsDelegateAndPaymentDistinguishesNewAndRetriedPayment() {
        SubscriptionService service = mock(SubscriptionService.class);
        BillController controller = new BillController(service);
        UUID billId = UUID.randomUUID();
        LocalDate from = LocalDate.of(2026, 1, 1);
        LocalDate to = LocalDate.of(2026, 1, 31);
        BillResponse bill = mock(BillResponse.class);
        BillPaymentResponse payment = mock(BillPaymentResponse.class);
        when(service.listBills(eq(USER_ID), eq(from), eq(to), any(Pageable.class))).thenReturn(mock(PageResponse.class));
        when(service.getBill(USER_ID, billId)).thenReturn(bill);
        when(service.payBill(eq(USER_ID), eq(billId), any())).thenReturn(payment);
        when(payment.created()).thenReturn(true, false);

        controller.list(JWT, from, to, 0, 10, "dueDate,desc");
        assertEquals(bill, controller.get(JWT, billId));
        assertEquals(HttpStatus.CREATED, controller.pay(JWT, billId, null).getStatusCode());
        assertEquals(HttpStatus.OK, controller.pay(JWT, billId, null).getStatusCode());
        assertEquals(HttpStatus.NO_CONTENT, controller.archive(JWT, billId).getStatusCode());
        verify(service).archiveBill(USER_ID, billId);
    }
}
