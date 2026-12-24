
package com.showpass.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

public class VenueSection {

    @NotBlank
    private String name;

    @Positive
    private Integer capacity;

    public VenueSection() {
    }

    public VenueSection(String name, Integer capacity) {
        this.name = name;
        this.capacity = capacity;
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public Integer getCapacity() { return capacity; }
    public void setCapacity(Integer capacity) { this.capacity = capacity; }
}
