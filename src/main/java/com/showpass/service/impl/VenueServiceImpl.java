
package com.showpass.service.impl;

import com.showpass.dto.request.VenueRequest;
import com.showpass.dto.request.VenueSectionRequest;
import com.showpass.dto.response.VenueResponse;
import com.showpass.dto.response.VenueSectionResponse;
import com.showpass.exception.BadRequestException;
import com.showpass.exception.ForbiddenException;
import com.showpass.exception.ResourceNotFoundException;
import com.showpass.model.User;
import com.showpass.model.enums.UserRole;
import com.showpass.model.Venue;
import com.showpass.model.VenueSection;
import com.showpass.repository.UserRepository;
import com.showpass.repository.VenueRepository;
import com.showpass.service.VenueService;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;

@Service
public class VenueServiceImpl implements VenueService {

    private final VenueRepository venueRepository;
    private final UserRepository userRepository;

    public VenueServiceImpl(
            VenueRepository venueRepository,
            UserRepository userRepository) {
        this.venueRepository = venueRepository;
        this.userRepository = userRepository;
    }

    @Override
    public VenueResponse createVenue(
            VenueRequest request,
            String ownerEmail) {

        User owner = findOwner(ownerEmail);

        if (owner.getRole() != UserRole.ORGANIZER) {
            throw new ForbiddenException(
                    "Only organizers can create venues");
        }

        validateSectionCapacity(request);

        Venue venue = new Venue(
                request.getName(),
                request.getAddress(),
                request.getCity(),
                request.getState(),
                request.getCountry(),
                request.getCapacity(),
                owner.getId()
        );

        List<VenueSection> sections = request.getSections()
                .stream()
                .map(section -> new VenueSection(
                        section.getName(),
                        section.getCapacity()))
                .toList();

        venue.setSections(sections);

        Venue savedVenue = venueRepository.save(venue);

        return mapToResponse(savedVenue);
    }

    @Override
    public VenueResponse getVenueById(String venueId) {

        Venue venue = venueRepository.findById(venueId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Venue not found with ID: " + venueId));

        return mapToResponse(venue);
    }

    @Override
    public List<VenueResponse> getMyVenues(String ownerEmail) {

        User owner = findOwner(ownerEmail);

        if (owner.getRole() != UserRole.ORGANIZER) {
            throw new ForbiddenException(
                    "Only organizers can view their venues");
        }

        return venueRepository.findByOwnerId(owner.getId())
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    public List<VenueResponse> getVenuesByCity(String city) {

        return venueRepository.findByCityIgnoreCaseAndActiveTrue(city)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    private User findOwner(String email) {

        String normalizedEmail = email.trim()
                .toLowerCase(Locale.ROOT);

        return userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Organizer not found"));
    }

    private void validateSectionCapacity(VenueRequest request) {

        int totalSectionCapacity = request.getSections()
                .stream()
                .mapToInt(VenueSectionRequest::getCapacity)
                .sum();

        if (totalSectionCapacity > request.getCapacity()) {
            throw new BadRequestException(
                    "Total section capacity cannot exceed venue capacity");
        }
    }

    private VenueResponse mapToResponse(Venue venue) {

        List<VenueSectionResponse> sections =
                venue.getSections()
                        .stream()
                        .map(section -> new VenueSectionResponse(
                                section.getName(),
                                section.getCapacity()))
                        .toList();

        return new VenueResponse(
                venue.getId(),
                venue.getName(),
                venue.getAddress(),
                venue.getCity(),
                venue.getState(),
                venue.getCountry(),
                venue.getCapacity(),
                venue.getOwnerId(),
                venue.isActive(),
                sections,
                venue.getCreatedAt()
        );
    }
}
