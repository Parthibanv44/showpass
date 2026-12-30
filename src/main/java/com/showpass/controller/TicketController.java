package com.showpass.controller;

import com.showpass.dto.request.CheckInTicketRequest;
import com.showpass.dto.response.TicketResponse;
import com.showpass.service.QrCodeService;
import com.showpass.service.TicketService;

import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/tickets")
public class TicketController {

    private final TicketService ticketService;
    private final QrCodeService qrCodeService;

    public TicketController(
            TicketService ticketService,
            QrCodeService qrCodeService
    ) {
        this.ticketService = ticketService;
        this.qrCodeService = qrCodeService;
    }

    @GetMapping("/my")
    public ResponseEntity<List<TicketResponse>> getMyTickets(
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                ticketService.getMyTickets(authentication.getName())
        );
    }

    @GetMapping("/{ticketId}")
    public ResponseEntity<TicketResponse> getTicketById(
            @PathVariable String ticketId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                ticketService.getTicketById(
                        ticketId,
                        authentication.getName()
                )
        );
    }

    @GetMapping(
            value = "/{ticketId}/qr",
            produces = MediaType.IMAGE_PNG_VALUE
    )
    public ResponseEntity<byte[]> getTicketQrCode(
            @PathVariable String ticketId,
            Authentication authentication
    ) {
        TicketResponse ticket = ticketService.getTicketById(
                ticketId,
                authentication.getName()
        );

        byte[] qrImage = qrCodeService.generateQrCode(
                ticket.qrToken(),
                300,
                300
        );

        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "inline; filename=\"showpass-ticket-"
                                + ticketId + ".png\""
                )
                .body(qrImage);
    }

    @PostMapping("/check-in")
    public ResponseEntity<TicketResponse> checkInTicket(
            @Valid @RequestBody CheckInTicketRequest request,
            Authentication authentication
    ) {
        TicketResponse response = ticketService.checkInTicket(
                request.qrToken(),
                authentication.getName()
        );

        return ResponseEntity.ok(response);
    }
}