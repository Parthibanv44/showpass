
package com.showpass.dto.response;

import com.showpass.model.enums.EventStatus;

import java.time.Instant;

public class EventResponse {

    private String id;
    private String title;
    private String description;
    private String category;
    private String organizerId;
    private String venueId;
    private Instant startDateTime;
    private Instant endDateTime;
    private EventStatus status;
    private Instant createdAt;

    public EventResponse(String id, String title, String description,
                         String category, String organizerId, String venueId,
                         Instant startDateTime, Instant endDateTime,
                         EventStatus status, Instant createdAt) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.category = category;
        this.organizerId = organizerId;
        this.venueId = venueId;
        this.startDateTime = startDateTime;
        this.endDateTime = endDateTime;
        this.status = status;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getCategory() { return category; }
    public String getOrganizerId() { return organizerId; }
    public String getVenueId() { return venueId; }
    public Instant getStartDateTime() { return startDateTime; }
    public Instant getEndDateTime() { return endDateTime; }
    public EventStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
}
