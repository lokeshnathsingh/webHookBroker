package com.project.webhookbroker.dto;

import jakarta.validation.constraints.NotBlank;

public record PublishEventRequest(
        @NotBlank(message = "Event type is required")
        String eventType,

        @NotBlank(message = "Payload is required")
        String payload
) {}