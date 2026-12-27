package com.showpass.controller;

import com.showpass.dto.response.EventResponse;
import com.showpass.model.enums.EventStatus;
import com.showpass.security.JwtService;
import com.showpass.service.EventService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = EventController.class)
class EventControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private EventService eventService;

    @Autowired
    private ApplicationContext context;

    @Autowired
    private RequestMappingHandlerMapping handlerMapping;

    @MockitoBean
    private JwtService jwtService;

    @Test
    @WithMockUser(roles = "CUSTOMER")
    void getPublishedEvents_shouldReturnEvents() throws Exception {

        when(eventService.getPublishedEvents())
                .thenReturn(List.of());

        mockMvc.perform(get("/api/v1/events"))
                .andDo(org.springframework.test.web.servlet.result.MockMvcResultHandlers.print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        verify(eventService).getPublishedEvents();
    }

    @Test
    @WithMockUser(username = "organizer@example.com", roles = "ORGANIZER")
    void getEventById_shouldReturnEvent() throws Exception {

        EventResponse response = new EventResponse(
                "event123",
                "Music Festival",
                "Live music event",
                "Music",
                "organizer123",
                "venue123",
                Instant.parse("2027-01-10T10:00:00Z"),
                Instant.parse("2027-01-10T15:00:00Z"),
                EventStatus.DRAFT,
                Instant.now()
        );

        when(eventService.getEventById(
                "event123",
                "organizer@example.com"
        )).thenReturn(response);

        mockMvc.perform(get("/api/v1/events/event123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("event123"))
                .andExpect(jsonPath("$.title").value("Music Festival"));

        verify(eventService).getEventById(
                "event123",
                "organizer@example.com"
        );
    }

    @Test
    void shouldRegisterEventController() {
        System.out.println("================================");
        System.out.println("EventController beans:");

        context.getBeansOfType(EventController.class)
                .forEach((name, bean) ->
                        System.out.println(name + " -> " + bean.getClass().getName()));

        System.out.println("================================");
    }

    @Test
    void shouldRegisterEventMappings() {
        handlerMapping.getHandlerMethods().forEach((mapping, method) -> {
            if (method.getBeanType().equals(EventController.class)) {
                System.out.println(mapping + " -> " + method);
            }
        });
    }
}