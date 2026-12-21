package com.opslens.api.incident.controller;


import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.opslens.api.application.dto.CreateApplicationRequest;
import com.opslens.api.auth.dto.LoginRequest;
import com.opslens.api.auth.dto.RegisterRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.json.JsonMapper;

import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class IncidentControllerIntegrationTest {

    @RegisterExtension
    static WireMockExtension wireMock = WireMockExtension.newInstance()
        .options(wireMockConfig().dynamicPort())
        .build();

    @Autowired MockMvc mockMvc;
    @Autowired JsonMapper objectMapper;

    private String userToken;
    private long appId;

    @BeforeEach
    void setup(TestInfo testInfo) throws Exception {
        var register = new RegisterRequest("inc-it@opslens.ai", "Test@1234", "Incident IT");
        mockMvc.perform(post("/api/v1/auth/register")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(register)));

        var login = new LoginRequest("inc-it@opslens.ai", "Test@1234");
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(login)))
            .andExpect(status().isOk())
            .andReturn();
        userToken = objectMapper.readTree(loginResult.getResponse().getContentAsString())
            .get("accessToken").asString();

        String appName = "App " + testInfo.getTestMethod()
            .map(java.lang.reflect.Method::getName).orElse("unknown");
        String healthUrl = wireMock.baseUrl() + "/health";
        var createApp = new CreateApplicationRequest(appName, healthUrl, null);
        MvcResult appResult = mockMvc.perform(post("/api/v1/applications")
            .header("Authorization", "Bearer " + userToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(createApp)))
            .andExpect(status().isCreated())
            .andReturn();
        appId = objectMapper.readTree(appResult.getResponse().getContentAsString())
            .get("id").asLong();
    }

    @Test
    void threeConsecutiveFailures_createsIncident() throws Exception {
        wireMock.stubFor(WireMock.get(WireMock.urlEqualTo("/health"))
            .willReturn(WireMock.aResponse().withStatus(500)));

        // Trigger 3 DOWN checks
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/v1/applications/" + appId + "/health/check")
                .header("Authorization", "Bearer " + userToken));
        }

        // Verify one OPEN incident exists
        mockMvc.perform(get("/api/v1/incidents")
            .param("applicationId", String.valueOf(appId))
            .header("Authorization", "Bearer " + userToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.content[0].status").value("OPEN"))
            .andExpect(jsonPath("$.content[0].type").value("HTTP_ERROR"))
            .andExpect(jsonPath("$.content[0].severity").value("HIGH"));
    }

    @Test
    void recovery_resolvesOpenIncident() throws Exception {
        // 3 failures → incident created
        wireMock.stubFor(WireMock.get(WireMock.urlEqualTo("/health"))
            .willReturn(WireMock.aResponse().withStatus(500)));
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/v1/applications/" + appId + "/health/check")
                .header("Authorization", "Bearer " + userToken));
        }

        // Now app becomes UP
        wireMock.stubFor(WireMock.get(WireMock.urlEqualTo("/health"))
            .willReturn(WireMock.aResponse().withStatus(200)));
        mockMvc.perform(post("/api/v1/applications/" + appId + "/health/check")
            .header("Authorization", "Bearer " + userToken));

        // Incident should now be RESOLVED
        mockMvc.perform(get("/api/v1/incidents")
            .param("applicationId", String.valueOf(appId))
            .header("Authorization", "Bearer " + userToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].status").value("RESOLVED"))
            .andExpect(jsonPath("$.content[0].resolvedAt").isNotEmpty());
    }

    @Test
    void acknowledge_transitionsOpenToAcknowledged() throws Exception {
        // Create an incident via 3 failures
        wireMock.stubFor(WireMock.get(WireMock.urlEqualTo("/health"))
            .willReturn(WireMock.aResponse().withStatus(500)));
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/v1/applications/" + appId + "/health/check")
                .header("Authorization", "Bearer " + userToken));
        }

        // Fetch incident id
        MvcResult listResult = mockMvc.perform(get("/api/v1/incidents")
            .param("applicationId", String.valueOf(appId))
            .header("Authorization", "Bearer " + userToken))
            .andReturn();
        long incidentId = objectMapper.readTree(listResult.getResponse().getContentAsString())
            .get("content").get(0).get("id").asLong();

        // Acknowledge
        mockMvc.perform(patch("/api/v1/incidents/" + incidentId + "/acknowledge")
            .header("Authorization", "Bearer " + userToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("ACKNOWLEDGED"))
            .andExpect(jsonPath("$.acknowledgedAt").isNotEmpty());
    }

    @Test
    void resolve_transitionsAcknowledgedToResolved() throws Exception {
        // Create + acknowledge
        wireMock.stubFor(WireMock.get(WireMock.urlEqualTo("/health"))
            .willReturn(WireMock.aResponse().withStatus(500)));
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/v1/applications/" + appId + "/health/check")
                .header("Authorization", "Bearer " + userToken));
        }
        MvcResult listResult = mockMvc.perform(get("/api/v1/incidents")
            .param("applicationId", String.valueOf(appId))
            .header("Authorization", "Bearer " + userToken))
            .andReturn();
        long incidentId = objectMapper.readTree(listResult.getResponse().getContentAsString())
            .get("content").get(0).get("id").asLong();

        mockMvc.perform(patch("/api/v1/incidents/" + incidentId + "/acknowledge")
            .header("Authorization", "Bearer " + userToken));

        // Resolve
        mockMvc.perform(patch("/api/v1/incidents/" + incidentId + "/resolve")
            .header("Authorization", "Bearer " + userToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("RESOLVED"))
            .andExpect(jsonPath("$.resolvedAt").isNotEmpty());
    }

    @Test
    void acknowledgeResolvedIncident_returns409() throws Exception {
        // Create incident
        wireMock.stubFor(WireMock.get(WireMock.urlEqualTo("/health"))
            .willReturn(WireMock.aResponse().withStatus(500)));
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/v1/applications/" + appId + "/health/check")
                .header("Authorization", "Bearer " + userToken));
        }
        MvcResult listResult = mockMvc.perform(get("/api/v1/incidents")
            .param("applicationId", String.valueOf(appId))
            .header("Authorization", "Bearer " + userToken))
            .andReturn();
        long incidentId = objectMapper.readTree(listResult.getResponse().getContentAsString())
            .get("content").get(0).get("id").asLong();

        // Resolve directly
        mockMvc.perform(patch("/api/v1/incidents/" + incidentId + "/resolve")
            .header("Authorization", "Bearer " + userToken));

        // Try to acknowledge → 409
        mockMvc.perform(patch("/api/v1/incidents/" + incidentId + "/acknowledge")
            .header("Authorization", "Bearer " + userToken))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("INVALID_STATE"));
    }

    @Test
    void listByApplication_returnsOnlyThatAppsIncidents() throws Exception {
        wireMock.stubFor(WireMock.get(WireMock.urlEqualTo("/health"))
            .willReturn(WireMock.aResponse().withStatus(500)));
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/v1/applications/" + appId + "/health/check")
                .header("Authorization", "Bearer " + userToken));
        }

        mockMvc.perform(get("/api/v1/applications/" + appId + "/incidents")
            .header("Authorization", "Bearer " + userToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1));
    }
}
