
package com.showpass.controller;

import com.showpass.dto.request.EventRequest;
import com.showpass.dto.request.EventUpdateRequest;
import com.showpass.dto.response.EventResponse;
import com.showpass.exception.BadRequestException;
import com.showpass.service.EventService;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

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

        String requesterEmail = authentication != null
                ? authentication.getName()
                : null;

        return ResponseEntity.ok(
                eventService.getEventById(id, requesterEmail)
        );
    }

    // Get all published events

    @GetMapping
    public ResponseEntity<Page<EventResponse>> searchPublishedEvents(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) LocalDate startDate,
            @RequestParam(required = false) LocalDate endDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "startDateTime") String sortBy,
            @RequestParam(defaultValue = "asc") String direction
    ) {
        if (page < 0 || size < 1 || size > 100) {
            throw new BadRequestException(
                    "Page must be non-negative and size must be between 1 and 100"
            );
        }

        Set<String> allowedSortFields = Set.of(
                "startDateTime",
                "endDateTime",
                "title",
                "createdAt"
        );

        if (!allowedSortFields.contains(sortBy)) {
            throw new BadRequestException("Invalid sort field");
        }

        Sort.Direction sortDirection;

        try {
            sortDirection = Sort.Direction.fromString(direction);
        } catch (IllegalArgumentException exception) {
            throw new BadRequestException(
                    "Sort direction must be 'asc' or 'desc'"
            );
        }

        PageRequest pageable = PageRequest.of(
                page,
                size,
                Sort.by(sortDirection, sortBy)
        );

        return ResponseEntity.ok(
                eventService.searchPublishedEvents(
                        keyword,
                        category,
                        city,
                        startDate,
                        endDate,
                        pageable
                )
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
