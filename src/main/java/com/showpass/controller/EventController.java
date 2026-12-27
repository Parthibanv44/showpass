
package com.showpass.controller;

import com.showpass.dto.request.EventRequest;
import com.showpass.dto.request.EventUpdateRequest;
import com.showpass.dto.response.EventResponse;
import com.showpass.service.EventService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/events")
public class EventController {

    private final EventService eventService;

    public EventController(EventService eventService) {
        this.eventService = eventService;
    }

    // Create a new event (Organizer only)
    @PostMapping
    public ResponseEntity<EventResponse> createEvent(
            @Valid @RequestBody EventRequest request,
            Authentication authentication) {

        EventResponse response = eventService.createEvent(
                request,
                authentication.getName()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // Get event by ID
    @GetMapping("/{id}")
    public ResponseEntity<EventResponse> getEventById(
            @PathVariable String id,
            Authentication authentication) {

        return ResponseEntity.ok(
                eventService.getEventById(id, authentication.getName())
        );
    }

    // Get all published events
    @GetMapping
    public ResponseEntity<List<EventResponse>> getPublishedEvents() {

        return ResponseEntity.ok(
                eventService.getPublishedEvents()
        );
    }

    // Get events created by the authenticated organizer
    @GetMapping("/my")
    public ResponseEntity<List<EventResponse>> getMyEvents(
            Authentication authentication) {

        return ResponseEntity.ok(
                eventService.getMyEvents(authentication.getName())
        );
    }

    // Update a draft event
    @PutMapping("/{id}")
    public ResponseEntity<EventResponse> updateEvent(
            @PathVariable String id,
            @Valid @RequestBody EventUpdateRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                eventService.updateEvent(
                        id,
                        request,
                        authentication.getName()
                )
        );
    }

    // Publish a draft event
    @PatchMapping("/{id}/publish")
    public ResponseEntity<EventResponse> publishEvent(
            @PathVariable String id,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                eventService.publishEvent(
                        id,
                        authentication.getName()
                )
        );
    }

    // Cancel a published event
    @PatchMapping("/{id}/cancel")
    public ResponseEntity<EventResponse> cancelEvent(
            @PathVariable String id,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                eventService.cancelEvent(
                        id,
                        authentication.getName()
                )
        );
    }
}
