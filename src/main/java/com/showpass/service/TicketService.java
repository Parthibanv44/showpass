package com.showpass.service;

import com.showpass.dto.response.TicketResponse;

import java.util.List;

public interface TicketService {

    List<TicketResponse> issueTickets(String orderId);

    List<TicketResponse> getMyTickets(String userEmail);

    TicketResponse getTicketById(
            String ticketId,
            String userEmail
    );
}