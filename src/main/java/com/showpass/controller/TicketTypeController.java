
package com.showpass.controller;

import com.showpass.dto.request.TicketTypeRequest;
import com.showpass.dto.response.TicketTypeResponse;
import com.showpass.service.TicketTypeService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/events/{eventId}/ticket-types")
public class TicketTypeController {

    private final TicketTypeService ticketTypeService;

    public TicketTypeController(TicketTypeService ticketTypeService) {
        this.ticketTypeService = ticketTypeService;
    }

    @PostMapping
    public ResponseEntity<TicketTypeResponse> createTicketType(
            @PathVariable String eventId,
            @Valid @RequestBody TicketTypeRequest request,
            Authentication authentication
    ) {
        TicketTypeResponse response =
                ticketTypeService.createTicketType(
                        eventId,
                        request,
                        authentication.getName()
                );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<List<TicketTypeResponse>> getTicketTypes(
            @PathVariable String eventId
    ) {
        return ResponseEntity.ok(
                ticketTypeService.getTicketTypesByEvent(eventId)
        );
    }
}
