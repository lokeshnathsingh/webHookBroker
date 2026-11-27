package com.project.webhookbroker.controller;

import com.project.webhookbroker.dto.PublishEventRequest;
import com.project.webhookbroker.entity.*;
import com.project.webhookbroker.repository.*;
import com.project.webhookbroker.service.WebhookDispatcherService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/events")
public class EventController {

    private final TenantRepository tenantRepository;
    private final WebhookEndpointRepository endpointRepository;
    private final EventRepository eventRepository;
    private final DeliveryAttemptRepository attemptRepository;
    private final WebhookDispatcherService dispatcherService;

    public EventController(TenantRepository tenantRepository,
                           WebhookEndpointRepository endpointRepository,
                           EventRepository eventRepository,
                           DeliveryAttemptRepository attemptRepository,
                           WebhookDispatcherService dispatcherService) {
        this.tenantRepository = tenantRepository;
        this.endpointRepository = endpointRepository;
        this.eventRepository = eventRepository;
        this.attemptRepository = attemptRepository;
        this.dispatcherService = dispatcherService;
    }

    @PostMapping
    public ResponseEntity<?> publishEvent(
            @RequestHeader("X-API-Key") String apiKey,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody PublishEventRequest request) {

        Tenant tenant = tenantRepository.findByApiKey(apiKey)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid API Key"));

        if (idempotencyKey != null && eventRepository.findByIdempotencyKey(idempotencyKey).isPresent()) {
            return ResponseEntity.ok(Map.of("message", "Duplicate event ignored (Idempotency-Key already processed)"));
        }

        Event event = new Event();
        event.setTenantId(tenant.getId());
        event.setEventType(request.eventType());
        event.setPayload(request.payload());
        event.setIdempotencyKey(idempotencyKey);
        Event savedEvent = eventRepository.save(event);

        List<WebhookEndpoint> matchingEndpoints = endpointRepository.findByTenantIdAndActiveTrue(tenant.getId())
                .stream()
                .filter(ep -> Arrays.asList(ep.getEventTypes().split(",")).contains(request.eventType()))
                .toList();

        for (WebhookEndpoint endpoint : matchingEndpoints) {
            DeliveryAttempt attempt = new DeliveryAttempt();
            attempt.setEvent(savedEvent);
            attempt.setEndpoint(endpoint);
            attempt.setStatus(DeliveryStatus.PENDING);
            DeliveryAttempt savedAttempt = attemptRepository.save(attempt);

            dispatcherService.dispatch(savedAttempt);
        }

        return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.of(
                "eventId", savedEvent.getId(),
                "dispatchedToEndpoints", matchingEndpoints.size(),
                "status", "ACCEPTED"
        ));
    }
}