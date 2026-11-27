package com.project.webhookbroker.repository;

import com.project.webhookbroker.entity.Event;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface EventRepository extends JpaRepository<Event, String> {
    Optional<Event> findByIdempotencyKey(String idempotencyKey);
}