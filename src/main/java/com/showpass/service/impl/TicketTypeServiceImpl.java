
package com.showpass.service.impl;

import com.showpass.dto.request.TicketTypeRequest;
import com.showpass.dto.response.TicketTypeResponse;
import com.showpass.exception.BadRequestException;
import com.showpass.exception.ForbiddenException;
import com.showpass.exception.ResourceNotFoundException;
import com.showpass.model.Event;
import com.showpass.model.TicketType;
import com.showpass.model.User;
import com.showpass.model.enums.EventStatus;
import com.showpass.model.enums.UserRole;
import com.showpass.repository.EventRepository;
import com.showpass.repository.TicketTypeRepository;
import com.showpass.repository.UserRepository;
import com.showpass.service.TicketTypeService;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;

@Service
public class TicketTypeServiceImpl implements TicketTypeService {

    private final TicketTypeRepository ticketTypeRepository;
    private final EventRepository eventRepository;
    private final UserRepository userRepository;

    public TicketTypeServiceImpl(
            TicketTypeRepository ticketTypeRepository,
            EventRepository eventRepository,
            UserRepository userRepository
    ) {
        this.ticketTypeRepository = ticketTypeRepository;
        this.eventRepository = eventRepository;
        this.userRepository = userRepository;
    }

    @Override
    public TicketTypeResponse createTicketType(
            String eventId,
            TicketTypeRequest request,
            String organizerEmail
    ) {
        User organizer = userRepository.findByEmail(
                organizerEmail.trim().toLowerCase(Locale.ROOT)
        ).orElseThrow(() ->
                new ResourceNotFoundException("Organizer not found")
        );

        if (organizer.getRole() != UserRole.ORGANIZER) {
            throw new ForbiddenException(
                    "Only organizers can create ticket types"
            );
        }

        Event event = eventRepository.findById(eventId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Event not found")
                );

        if (!event.getOrganizerId().equals(organizer.getId())) {
            throw new ForbiddenException(
                    "You are not authorized to manage this event"
            );
        }

        if (event.getStatus() != EventStatus.DRAFT) {
            throw new BadRequestException(
                    "Ticket types can only be added to draft events"
            );
        }

        if (request.getMaxPerOrder() > request.getTotalQuantity()) {
            throw new BadRequestException(
                    "Maximum tickets per order cannot exceed total quantity"
            );
        }

        String ticketName = request.getName().trim();

        if (ticketTypeRepository.existsByEventIdAndNameIgnoreCase(
                eventId, ticketName
        )) {
            throw new BadRequestException(
                    "Ticket type already exists for this event"
            );
        }

        TicketType ticketType = new TicketType();
        ticketType.setEventId(eventId);
        ticketType.setName(ticketName);
        ticketType.setDescription(request.getDescription());
        ticketType.setPrice(request.getPrice());
        ticketType.setTotalQuantity(request.getTotalQuantity());
        ticketType.setAvailableQuantity(request.getTotalQuantity());
        ticketType.setSoldQuantity(0);
        ticketType.setMaxPerOrder(request.getMaxPerOrder());
        ticketType.setActive(true);

        return mapToResponse(ticketTypeRepository.save(ticketType));
    }

    @Override
    public List<TicketTypeResponse> getTicketTypesByEvent(String eventId) {

        if (!eventRepository.existsById(eventId)) {
            throw new ResourceNotFoundException("Event not found");
        }

        return ticketTypeRepository.findByEventIdAndActiveTrue(eventId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    private TicketTypeResponse mapToResponse(TicketType ticketType) {
        return new TicketTypeResponse(
                ticketType.getId(),
                ticketType.getEventId(),
                ticketType.getName(),
                ticketType.getDescription(),
                ticketType.getPrice(),
                ticketType.getTotalQuantity(),
                ticketType.getAvailableQuantity(),
                ticketType.getSoldQuantity(),
                ticketType.getMaxPerOrder(),
                ticketType.isActive(),
                ticketType.getCreatedAt()
        );
    }
}
