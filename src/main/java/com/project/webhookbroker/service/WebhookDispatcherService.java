package com.project.webhookbroker.service;

import com.project.webhookbroker.entity.DeliveryAttempt;
import com.project.webhookbroker.entity.DeliveryStatus;
import com.project.webhookbroker.repository.DeliveryAttemptRepository;
import com.project.webhookbroker.util.HmacUtil;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.LocalDateTime;

@Service
public class WebhookDispatcherService {

    private final RestClient restClient;
    private final DeliveryAttemptRepository attemptRepository;

    public WebhookDispatcherService(RestClient restClient, DeliveryAttemptRepository attemptRepository) {
        this.restClient = restClient;
        this.attemptRepository = attemptRepository;
    }

    @Async
    public void dispatch(DeliveryAttempt attempt) {
        System.out.println("Dispatching webhook on thread: " + Thread.currentThread());

        String payload = attempt.getEvent().getPayload();
        String secret = attempt.getEndpoint().getSecretKey();
        String signature = HmacUtil.generateSignature(payload, secret);

        try {
            ResponseEntity<String> response = restClient.post()
                    .uri(attempt.getEndpoint().getTargetUrl())
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Webhook-Signature", signature)
                    .header("X-Event-Type", attempt.getEvent().getEventType())
                    .body(payload)
                    .retrieve()
                    .toEntity(String.class);

            attempt.setStatus(DeliveryStatus.SUCCESS);
            attempt.setHttpStatus(response.getStatusCode().value());
            attempt.setResponseBody(response.getBody());
            attempt.setAttemptCount(attempt.getAttemptCount() + 1);
            attempt.setNextRetryAt(null);
            attemptRepository.save(attempt);

            System.out.println("Webhook delivered successfully! Attempt ID: " + attempt.getId());

        } catch (Exception ex) {
            handleFailure(attempt, ex.getMessage());
        }
    }

    private void handleFailure(DeliveryAttempt attempt, String errorMessage) {
        int newCount = attempt.getAttemptCount() + 1;
        attempt.setAttemptCount(newCount);
        attempt.setResponseBody(errorMessage);

        if (newCount >= 3) {
            attempt.setStatus(DeliveryStatus.DLQ);
            attempt.setNextRetryAt(null);
            System.out.println("Moved to DLQ after 3 failures. Attempt ID: " + attempt.getId());
        } else {
            attempt.setStatus(DeliveryStatus.FAILED);
            attempt.setNextRetryAt(LocalDateTime.now().plusSeconds(15L * newCount));
            System.out.println("Delivery failed. Scheduled retry #" + newCount + " for Attempt ID: " + attempt.getId());
        }
        attemptRepository.save(attempt);
    }
}