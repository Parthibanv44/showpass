
package com.showpass.dto.response;

import com.showpass.model.enums.ReservationStatus;

import java.time.Instant;

public class ReservationResponse {

    private String id;
    private String userId;
    private String eventId;
    private String ticketTypeId;
    private int quantity;
    private ReservationStatus status;
    private Instant expiresAt;
    private Instant createdAt;

    public ReservationResponse(
            String id,
            String userId,
            String eventId,
            String ticketTypeId,
            int quantity,
            ReservationStatus status,
            Instant expiresAt,
            Instant createdAt
    ) {
        this.id = id;
        this.userId = userId;
        this.eventId = eventId;
        this.ticketTypeId = ticketTypeId;
        this.quantity = quantity;
        this.status = status;
        this.expiresAt = expiresAt;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public String getUserId() { return userId; }
    public String getEventId() { return eventId; }
    public String getTicketTypeId() { return ticketTypeId; }
    public int getQuantity() { return quantity; }
    public ReservationStatus getStatus() { return status; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getCreatedAt() { return createdAt; }
}
