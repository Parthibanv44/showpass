package com.showpass.dto.response;

import com.showpass.model.enums.TicketStatus;

import java.time.Instant;

public record TicketResponse(
        String id,
        String ticketNumber,
        String qrToken,
        String orderId,
        String userId,
        String eventId,
        String ticketTypeId,
        TicketStatus status,
        Instant createdAt,
        Instant checkedInAt
) {}