package com.opslens.api.monitoring.controller;

import com.opslens.api.common.dto.PageResponse;
import com.opslens.api.monitoring.dto.ApplicationHealthResponse;
import com.opslens.api.monitoring.dto.HealthCheckResultResponse;
import com.opslens.api.monitoring.entity.HealthCheckResult;
import com.opslens.api.monitoring.service.ApplicationHealthService;
import com.opslens.api.monitoring.service.HealthCheckService;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/applications/{id}/health")
public class ApplicationHealthController {

    private final ApplicationHealthService healthService;
    private final HealthCheckService checkService;

    public ApplicationHealthController(ApplicationHealthService healthService,
                                       HealthCheckService checkService) {
        this.healthService = healthService;
        this.checkService = checkService;
    }

    @GetMapping
    public ApplicationHealthResponse getHealth(@PathVariable Long id) {
        return healthService.getHealth(id);
    }

    @GetMapping("/history")
    public PageResponse<HealthCheckResultResponse> getHistory(
            @PathVariable Long id,
            @PageableDefault(size = 50, sort = "checkedAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return healthService.getHistory(id, pageable);
    }

    @PostMapping("/check")
    public ResponseEntity<HealthCheckResultResponse> manualCheck(@PathVariable Long id) {
        HealthCheckResult result = checkService.check(id);
        return ResponseEntity.ok(new HealthCheckResultResponse(
            result.getId(), result.getStatus(), result.getHttpStatus(),
            result.getResponseTimeMs(), result.getErrorMessage(), result.getCheckedAt()
        ));
    }
}