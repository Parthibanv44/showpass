
package com.showpass.dto.response;

import java.time.Instant;
import java.util.List;

public class VenueResponse {

    private String id;
    private String name;
    private String address;
    private String city;
    private String state;
    private String country;
    private Integer capacity;
    private String ownerId;
    private boolean active;
    private List<VenueSectionResponse> sections;
    private Instant createdAt;

    public VenueResponse(
            String id,
            String name,
            String address,
            String city,
            String state,
            String country,
            Integer capacity,
            String ownerId,
            boolean active,
            List<VenueSectionResponse> sections,
            Instant createdAt) {

        this.id = id;
        this.name = name;
        this.address = address;
        this.city = city;
        this.state = state;
        this.country = country;
        this.capacity = capacity;
        this.ownerId = ownerId;
        this.active = active;
        this.sections = sections;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getAddress() { return address; }
    public String getCity() { return city; }
    public String getState() { return state; }
    public String getCountry() { return country; }
    public Integer getCapacity() { return capacity; }
    public String getOwnerId() { return ownerId; }
    public boolean isActive() { return active; }
    public List<VenueSectionResponse> getSections() { return sections; }
    public Instant getCreatedAt() { return createdAt; }
}
