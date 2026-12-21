package com.opslens.api.incident.controller;

import com.opslens.api.common.dto.PageResponse;
import com.opslens.api.incident.dto.IncidentResponse;
import com.opslens.api.incident.service.IncidentService;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/applications/{id}/incidents")
public class ApplicationIncidentController {

    private final IncidentService incidentService;

    public ApplicationIncidentController(IncidentService incidentService) {
        this.incidentService = incidentService;
    }

    @GetMapping
    public PageResponse<IncidentResponse> list(
            @PathVariable Long id,
            @PageableDefault(size = 20, sort = "detectedAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return incidentService.listByApplication(id, pageable);
    }
}