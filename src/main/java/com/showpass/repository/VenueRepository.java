
package com.showpass.repository;

import com.showpass.model.Venue;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface VenueRepository extends MongoRepository<Venue, String> {

    List<Venue> findByOwnerId(String ownerId);

    List<Venue> findByCityIgnoreCaseAndActiveTrue(String city);

    List<Venue> findByActiveTrue();
}
