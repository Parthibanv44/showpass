package com.showpass.repository;

import com.showpass.model.Event;
import com.showpass.model.enums.EventStatus;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface EventRepository extends MongoRepository<Event, String> {

    List<Event> findByOrganizerId(String organizerId);

    List<Event> findByStatus(EventStatus status);

    List<Event> findByCategoryIgnoreCase(String category);
}
