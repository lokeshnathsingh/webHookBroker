package com.project.webhookbroker.service;

import com.project.webhookbroker.entity.DeliveryAttempt;
import com.project.webhookbroker.entity.DeliveryStatus;
import com.project.webhookbroker.repository.DeliveryAttemptRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Component
public class WebhookRetryScheduler {

    private final DeliveryAttemptRepository attemptRepository;
    private final WebhookDispatcherService dispatcherService;

    public WebhookRetryScheduler(DeliveryAttemptRepository attemptRepository,
                                 WebhookDispatcherService dispatcherService) {
        this.attemptRepository = attemptRepository;
        this.dispatcherService = dispatcherService;
    }

    @Scheduled(fixedDelay = 10000)
    public void processRetries() {
        List<DeliveryAttempt> dueAttempts = attemptRepository
                .findByStatusAndNextRetryAtBefore(DeliveryStatus.FAILED, LocalDateTime.now());

        if (!dueAttempts.isEmpty()) {
            System.out.println("Retry Scheduler picked up " + dueAttempts.size() + " failed attempt(s).");
            for (DeliveryAttempt attempt : dueAttempts) {
                dispatcherService.dispatch(attempt);
            }
        }
    }
}