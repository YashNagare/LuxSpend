package com.luxspend.backend.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.UUID;

import com.luxspend.backend.notification.dto.NotificationResponse;
import com.luxspend.backend.notification.dto.UnreadNotificationCountResponse;
import com.luxspend.backend.transaction.dto.PageResponse;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;

class NotificationControllerTest {

    private static final UUID USER_ID = UUID.randomUUID();
    private static final Jwt JWT = Jwt.withTokenValue("access-token")
            .header("alg", "none")
            .subject(USER_ID.toString())
            .build();

    @Test
    void notificationEndpointsDelegateAndEnforcePageBounds() {
        NotificationService service = mock(NotificationService.class);
        NotificationController controller = new NotificationController(service);
        UUID notificationId = UUID.randomUUID();
        UnreadNotificationCountResponse unread = mock(UnreadNotificationCountResponse.class);
        when(service.list(eq(USER_ID), eq(NotificationType.BILL_DUE_SOON), eq(true), any(Pageable.class)))
                .thenReturn(mock(PageResponse.class));
        when(service.unreadCount(USER_ID)).thenReturn(unread);

        controller.list(JWT, NotificationType.BILL_DUE_SOON, true, 0, 25, "createdAt,asc");
        assertEquals(unread, controller.unreadCount(JWT));
        assertEquals(HttpStatus.NO_CONTENT, controller.markRead(JWT, notificationId).getStatusCode());
        assertEquals(HttpStatus.NO_CONTENT, controller.markAllRead(JWT).getStatusCode());
        assertEquals(HttpStatus.NO_CONTENT, controller.dismiss(JWT, notificationId).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(
                ResponseStatusException.class,
                () -> controller.list(JWT, null, false, 0, 101, "createdAt")
        ).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(
                ResponseStatusException.class,
                () -> controller.list(JWT, null, false, 0, 20, "createdAt,invalid")
        ).getStatusCode());
        verify(service).markAllRead(USER_ID);
        verify(service).dismiss(USER_ID, notificationId);
    }
}
