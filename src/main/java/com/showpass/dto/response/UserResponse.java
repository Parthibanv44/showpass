package com.showpass.dto.response;

import com.showpass.model.enums.UserRole;

import java.time.Instant;

public class UserResponse {

    private String id;
    private String name;
    private String email;
    private UserRole role;
    private boolean active;
    private Instant createdAt;

    public UserResponse() {
    }

    public UserResponse(
            String id,
            String name,
            String email,
            UserRole role,
            boolean active,
            Instant createdAt) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.role = role;
        this.active = active;
        this.createdAt = createdAt;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public UserRole getRole() {
        return role;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}