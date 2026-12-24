
package com.showpass.controller;

import com.showpass.dto.request.VenueRequest;
import com.showpass.dto.response.VenueResponse;
import com.showpass.service.VenueService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/venues")
public class VenueController {

    private final VenueService venueService;

    public VenueController(VenueService venueService) {
        this.venueService = venueService;
    }

    @PostMapping
    public ResponseEntity<VenueResponse> createVenue(
            @Valid @RequestBody VenueRequest request,
            Authentication authentication) {

        VenueResponse response = venueService.createVenue(
                request,
                authentication.getName());

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<VenueResponse> getVenueById(
            @PathVariable String id) {

        return ResponseEntity.ok(
                venueService.getVenueById(id));
    }

    @GetMapping("/my")
    public ResponseEntity<List<VenueResponse>> getMyVenues(
            Authentication authentication) {

        return ResponseEntity.ok(
                venueService.getMyVenues(authentication.getName()));
    }

    @GetMapping("/city/{city}")
    public ResponseEntity<List<VenueResponse>> getVenuesByCity(
            @PathVariable String city) {

        return ResponseEntity.ok(
                venueService.getVenuesByCity(city));
    }
}
