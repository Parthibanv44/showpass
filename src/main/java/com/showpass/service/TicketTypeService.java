
package com.showpass.service;

import com.showpass.dto.request.TicketTypeRequest;
import com.showpass.dto.response.TicketTypeResponse;

import java.util.List;

public interface TicketTypeService {

    TicketTypeResponse createTicketType(
            String eventId,
            TicketTypeRequest request,
            String organizerEmail
    );

    List<TicketTypeResponse> getTicketTypesByEvent(String eventId);

}
