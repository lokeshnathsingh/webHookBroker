package com.project.webhookbroker.repository;

import com.project.webhookbroker.entity.WebhookEndpoint;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface WebhookEndpointRepository extends JpaRepository<WebhookEndpoint, String> {
    List<WebhookEndpoint> findByTenantIdAndActiveTrue(String tenantId);
}