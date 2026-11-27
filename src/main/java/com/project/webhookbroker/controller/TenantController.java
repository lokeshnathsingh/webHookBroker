package com.project.webhookbroker.controller;

import com.project.webhookbroker.dto.CreateTenantRequest;
import com.project.webhookbroker.entity.Tenant;
import com.project.webhookbroker.repository.TenantRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/tenants")
public class TenantController {

    private final TenantRepository tenantRepository;

    public TenantController(TenantRepository tenantRepository) {
        this.tenantRepository = tenantRepository;
    }

    @PostMapping
    public ResponseEntity<Tenant> createTenant(@Valid @RequestBody CreateTenantRequest request) {
        Tenant tenant = new Tenant();
        tenant.setName(request.name());
        tenant.setApiKey("wh_live_" + UUID.randomUUID().toString().replace("-", ""));

        return ResponseEntity.status(HttpStatus.CREATED).body(tenantRepository.save(tenant));
    }
}