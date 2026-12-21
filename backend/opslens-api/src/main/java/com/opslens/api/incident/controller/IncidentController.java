package com.opslens.api.incident.controller;

import com.opslens.api.common.dto.PageResponse;
import com.opslens.api.incident.dto.IncidentResponse;
import com.opslens.api.incident.entity.IncidentSeverity;
import com.opslens.api.incident.entity.IncidentStatus;
import com.opslens.api.incident.service.IncidentService;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/incidents")
public class IncidentController {

    private final IncidentService incidentService;

    public IncidentController(IncidentService incidentService) {
        this.incidentService = incidentService;
    }

    @GetMapping
    public PageResponse<IncidentResponse> list(
            @PageableDefault(size = 20, sort = "detectedAt", direction = Sort.Direction.DESC)
            Pageable pageable,
            @RequestParam(required = false) IncidentStatus status,
            @RequestParam(required = false) IncidentSeverity severity,
            @RequestParam(required = false) Long applicationId) {
        return incidentService.list(pageable, status, severity, applicationId);
    }

    @GetMapping("/{id}")
    public IncidentResponse getById(@PathVariable Long id) {
        return incidentService.getById(id);
    }

    @PatchMapping("/{id}/acknowledge")
    public IncidentResponse acknowledge(@PathVariable Long id) {
        return incidentService.acknowledge(id);
    }

    @PatchMapping("/{id}/resolve")
    public IncidentResponse resolve(@PathVariable Long id) {
        return incidentService.resolve(id);
    }
}