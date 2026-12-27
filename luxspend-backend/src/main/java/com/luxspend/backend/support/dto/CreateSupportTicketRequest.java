package com.luxspend.backend.support.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateSupportTicketRequest(
        @NotBlank @Size(max = 150) String subject,
        @NotBlank @Size(max = 5000) String message
) {
}
