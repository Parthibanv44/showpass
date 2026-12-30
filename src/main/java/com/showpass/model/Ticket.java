package com.showpass.model;

import com.showpass.model.base.BaseDocument;
import com.showpass.model.enums.TicketStatus;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "tickets")
@CompoundIndex(
        name = "order_ticket_sequence_unique",
        def = "{'orderId': 1, 'ticketSequence': 1}",
        unique = true
)
public class Ticket extends BaseDocument {

    @NotBlank
    @Indexed(unique = true)
    private String ticketNumber;

    @NotBlank
    @Indexed(unique = true)
    private String qrToken;

    @NotBlank
    @Indexed
    private String orderId;

    @NotNull
    private Integer ticketSequence;

    @NotBlank
    @Indexed
    private String userId;

    @NotBlank
    @Indexed
    private String eventId;

    @NotBlank
    private String ticketTypeId;

    @NotNull
    private TicketStatus status = TicketStatus.ISSUED;

    private Instant checkedInAt;

    public String getTicketNumber() {
        return ticketNumber;
    }

    public void setTicketNumber(String ticketNumber) {
        this.ticketNumber = ticketNumber;
    }

    public String getQrToken() {
        return qrToken;
    }

    public void setQrToken(String qrToken) {
        this.qrToken = qrToken;
    }

    public String getOrderId() {
        return orderId;
    }

    public void setOrderId(String orderId) {
        this.orderId = orderId;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getEventId() {
        return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
    }

    public String getTicketTypeId() {
        return ticketTypeId;
    }

    public void setTicketTypeId(String ticketTypeId) {
        this.ticketTypeId = ticketTypeId;
    }

    public TicketStatus getStatus() {
        return status;
    }

    public void setStatus(TicketStatus status) {
        this.status = status;
    }

    public Instant getCheckedInAt() {
        return checkedInAt;
    }

    public void setCheckedInAt(Instant checkedInAt) {
        this.checkedInAt = checkedInAt;
    }

    public Integer getTicketSequence() {
        return ticketSequence;
    }

    public void setTicketSequence(Integer ticketSequence) {
        this.ticketSequence = ticketSequence;
    }
}