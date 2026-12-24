
package com.showpass.dto.response;

public class VenueSectionResponse {

    private String name;
    private Integer capacity;

    public VenueSectionResponse(String name, Integer capacity) {
        this.name = name;
        this.capacity = capacity;
    }

    public String getName() { return name; }
    public Integer getCapacity() { return capacity; }
}
