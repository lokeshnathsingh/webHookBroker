package com.project.webhookbroker.controller;

import com.project.webhookbroker.entity.DeliveryAttempt;
import com.project.webhookbroker.entity.DeliveryStatus;
import com.project.webhookbroker.entity.Tenant;
import com.project.webhookbroker.repository.DeliveryAttemptRepository;
import com.project.webhookbroker.repository.TenantRepository;
import com.project.webhookbroker.service.WebhookDispatcherService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/dlq")
public class DlqController {

    private final TenantRepository tenantRepository;
    private final DeliveryAttemptRepository attemptRepository;
    private final WebhookDispatcherService dispatcherService;

    public DlqController(TenantRepository tenantRepository,
                         DeliveryAttemptRepository attemptRepository,
                         WebhookDispatcherService dispatcherService) {
        this.tenantRepository = tenantRepository;
        this.attemptRepository = attemptRepository;
        this.dispatcherService = dispatcherService;
    }

    @GetMapping
    public ResponseEntity<List>getDlqAttempts(@RequestHeader("X-API-Key") String apiKey) {
        Tenant tenant = tenantRepository.findByApiKey(apiKey)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid API Key"));

        List dlqList = attemptRepository
                .findByEndpointTenantIdAndStatus(tenant.getId(), DeliveryStatus.DLQ)
                .stream()
                .map(attempt -> Map.<String, Object>of(
                        "attemptId", attempt.getId(),
                        "eventId", attempt.getEvent().getId(),
                        "eventType", attempt.getEvent().getEventType(),
                        "targetUrl", attempt.getEndpoint().getTargetUrl(),
                        "attemptCount", attempt.getAttemptCount(),
                        "status", attempt.getStatus().name(),
                        "lastError", attempt.getResponseBody() != null ? attempt.getResponseBody() : ""
                ))
                .toList();

        return ResponseEntity.ok(dlqList);
    }

    @PostMapping("/{attemptId}/replay")
    public ResponseEntity<?> replayAttempt(
            @RequestHeader("X-API-Key") String apiKey,
            @PathVariable String attemptId) {

        Tenant tenant = tenantRepository.findByApiKey(apiKey)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid API Key"));

        DeliveryAttempt attempt = attemptRepository.findWithDetailsById(attemptId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Attempt not found"));

        if (!attempt.getEndpoint().getTenant().getId().equals(tenant.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }

        attempt.setStatus(DeliveryStatus.PENDING);
        attempt.setAttemptCount(0);
        attempt.setNextRetryAt(null);
        DeliveryAttempt saved = attemptRepository.save(attempt);

        dispatcherService.dispatch(saved);

        return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.of(
                "attemptId", saved.getId(),
                "status", "REPLAY_TRIGGERED"
        ));
    }
}