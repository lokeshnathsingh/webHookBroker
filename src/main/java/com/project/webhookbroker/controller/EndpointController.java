package com.project.webhookbroker.controller;

import com.project.webhookbroker.dto.CreateEndpointRequest;
import com.project.webhookbroker.entity.Tenant;
import com.project.webhookbroker.entity.WebhookEndpoint;
import com.project.webhookbroker.repository.TenantRepository;
import com.project.webhookbroker.repository.WebhookEndpointRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/endpoints")
public class EndpointController {

    private final TenantRepository tenantRepository;
    private final WebhookEndpointRepository endpointRepository;

    public EndpointController(TenantRepository tenantRepository, WebhookEndpointRepository endpointRepository) {
        this.tenantRepository = tenantRepository;
        this.endpointRepository = endpointRepository;
    }

    @PostMapping
    public ResponseEntity<WebhookEndpoint> registerEndpoint(
            @RequestHeader("X-API-Key") String apiKey,
            @Valid @RequestBody CreateEndpointRequest request) {

        Tenant tenant = tenantRepository.findByApiKey(apiKey)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid API Key"));

        WebhookEndpoint endpoint = new WebhookEndpoint();
        endpoint.setTenant(tenant);
        endpoint.setTargetUrl(request.targetUrl());
        endpoint.setEventTypes(request.eventTypes());
        endpoint.setSecretKey("whsec_" + UUID.randomUUID().toString().replace("-", ""));
        endpoint.setActive(true);

        return ResponseEntity.status(HttpStatus.CREATED).body(endpointRepository.save(endpoint));
    }

    @GetMapping
    public ResponseEntity<List<WebhookEndpoint>> getEndpoints(@RequestHeader("X-API-Key") String apiKey) {
        Tenant tenant = tenantRepository.findByApiKey(apiKey)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid API Key"));

        return ResponseEntity.ok(endpointRepository.findByTenantIdAndActiveTrue(tenant.getId()));
    }
}