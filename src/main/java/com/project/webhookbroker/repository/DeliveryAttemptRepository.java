package com.project.webhookbroker.repository;

import com.project.webhookbroker.entity.DeliveryAttempt;
import com.project.webhookbroker.entity.DeliveryStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface DeliveryAttemptRepository extends JpaRepository<DeliveryAttempt, String> {

    @EntityGraph(attributePaths = {"event", "endpoint"})
    List<DeliveryAttempt> findByStatusAndNextRetryAtBefore(DeliveryStatus status, LocalDateTime now);

    @EntityGraph(attributePaths = {"event", "endpoint"})
    List<DeliveryAttempt> findByEndpointTenantIdAndStatus(String tenantId, DeliveryStatus status);

    @EntityGraph(attributePaths = {"event", "endpoint"})
    Optional<DeliveryAttempt> findWithDetailsById(String id);
}