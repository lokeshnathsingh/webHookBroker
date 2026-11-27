package com.project.webhookbroker.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
public class MockReceiverController {

    @PostMapping("/mock-receiver")
    public ResponseEntity<String> receiveWebhook(
            @RequestHeader(value = "X-Webhook-Signature", required = false) String signature,
            @RequestHeader(value = "X-Event-Type", required = false) String eventType,
            @RequestParam(value = "fail", defaultValue = "false") boolean fail,
            @RequestBody String payload) {

        System.out.println("=== MOCK RECEIVER HIT ===");
        System.out.println("Event Type: " + eventType);
        System.out.println("Signature : " + signature);
        System.out.println("Payload   : " + payload);

        if (fail) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Simulated Server Failure");
        }
        return ResponseEntity.ok("Webhook Received!");
    }
}