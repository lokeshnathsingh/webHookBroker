package com.project.webhookbroker.dto;

import jakarta.validation.constraints.NotBlank;

public record CreateEndpointRequest(
        @NotBlank(message = "Target URL is required")
        String targetUrl,

        @NotBlank(message = "At least one event type is required (e.g., payment.success)")
        String eventTypes
) {}