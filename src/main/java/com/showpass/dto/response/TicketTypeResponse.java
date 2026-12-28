
package com.showpass.dto.response;

import java.math.BigDecimal;
import java.time.Instant;

public class TicketTypeResponse {

    private String id;
    private String eventId;
    private String name;
    private String description;
    private BigDecimal price;
    private int totalQuantity;
    private int availableQuantity;
    private int soldQuantity;
    private int maxPerOrder;
    private boolean active;
    private Instant createdAt;

    public TicketTypeResponse(
            String id,
            String eventId,
            String name,
            String description,
            BigDecimal price,
            int totalQuantity,
            int availableQuantity,
            int soldQuantity,
            int maxPerOrder,
            boolean active,
            Instant createdAt
    ) {
        this.id = id;
        this.eventId = eventId;
        this.name = name;
        this.description = description;
        this.price = price;
        this.totalQuantity = totalQuantity;
        this.availableQuantity = availableQuantity;
        this.soldQuantity = soldQuantity;
        this.maxPerOrder = maxPerOrder;
        this.active = active;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public String getEventId() { return eventId; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public BigDecimal getPrice() { return price; }
    public int getTotalQuantity() { return totalQuantity; }
    public int getAvailableQuantity() { return availableQuantity; }
    public int getSoldQuantity() { return soldQuantity; }
    public int getMaxPerOrder() { return maxPerOrder; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
}
