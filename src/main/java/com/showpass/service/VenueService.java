
package com.showpass.service;

import com.showpass.dto.request.VenueRequest;
import com.showpass.dto.response.VenueResponse;

import java.util.List;

public interface VenueService {

    VenueResponse createVenue(VenueRequest request, String ownerEmail);

    VenueResponse getVenueById(String venueId);

    List<VenueResponse> getMyVenues(String ownerEmail);

    List<VenueResponse> getVenuesByCity(String city);
}
