package com.opslens.api.monitoring.service;

import com.opslens.api.monitoring.dto.HttpCheckOutcome;
import com.opslens.api.monitoring.entity.HealthStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

@Component
public class HttpHealthChecker {

    private final RestClient restClient;

    public HttpHealthChecker(RestClient healthRestClient) {
        this.restClient = healthRestClient;
    }

    public HttpCheckOutcome check(String url) {
        long start = System.currentTimeMillis();
        try {
            var response = restClient.get()
                .uri(url)
                .retrieve()
                .toBodilessEntity();

            long duration = System.currentTimeMillis() - start;
            boolean ok = response.getStatusCode().is2xxSuccessful();

            return new HttpCheckOutcome(
                ok ? HealthStatus.UP : HealthStatus.DOWN,
                response.getStatusCode().value(),
                duration,
                ok ? null : "Unexpected status " + response.getStatusCode().value()
            );
        } catch (RestClientResponseException e) {
            long duration = System.currentTimeMillis() - start;
            return new HttpCheckOutcome(
                HealthStatus.DOWN,
                e.getStatusCode().value(),
                duration,
                e.getStatusText()
            );
        } catch (ResourceAccessException e) {
            long duration = System.currentTimeMillis() - start;
            return new HttpCheckOutcome(
                HealthStatus.DOWN,
                null,
                duration,
                e.getMessage()  // timeout, DNS, connexion refusée…
            );
        } catch (Exception e) {
            long duration = System.currentTimeMillis() - start;
            return new HttpCheckOutcome(
                HealthStatus.DOWN,
                null,
                duration,
                e.getClass().getSimpleName() + ": " + e.getMessage()
            );
        }
    }
}