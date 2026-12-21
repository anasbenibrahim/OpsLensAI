package com.opslens.api.monitoring.controller;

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
class HealthControllerIntegrationTest {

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
        var register = new RegisterRequest("mon-it@opslens.ai", "Test@1234", "Monitor IT");
        mockMvc.perform(post("/api/v1/auth/register")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(register)));

        var login = new LoginRequest("mon-it@opslens.ai", "Test@1234");
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(login)))
            .andExpect(status().isOk())
            .andReturn();
        userToken = objectMapper.readTree(loginResult.getResponse().getContentAsString())
            .get("accessToken").asString();

        String methodName = testInfo.getTestMethod()
            .map(java.lang.reflect.Method::getName)
            .orElse("unknown");
        String appName = "Monitored App " + methodName;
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
    void manualCheck_againstHealthyEndpoint_returnsUp() throws Exception {
        wireMock.stubFor(WireMock.get(WireMock.urlEqualTo("/health"))
            .willReturn(WireMock.aResponse().withStatus(200)));

        mockMvc.perform(post("/api/v1/applications/" + appId + "/health/check")
            .header("Authorization", "Bearer " + userToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UP"))
            .andExpect(jsonPath("$.httpStatus").value(200))
            .andExpect(jsonPath("$.responseTimeMs").isNumber());
    }

    @Test
    void manualCheck_againstFailingEndpoint_returnsDown() throws Exception {
        wireMock.stubFor(WireMock.get(WireMock.urlEqualTo("/health"))
            .willReturn(WireMock.aResponse().withStatus(500)));

        mockMvc.perform(post("/api/v1/applications/" + appId + "/health/check")
            .header("Authorization", "Bearer " + userToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("DOWN"))
            .andExpect(jsonPath("$.httpStatus").value(500));
    }

    @Test
    void manualCheck_againstTimeout_returnsDown() throws Exception {
        wireMock.stubFor(WireMock.get(WireMock.urlEqualTo("/health"))
            .willReturn(WireMock.aResponse().withFixedDelay(7000).withStatus(200)));

        mockMvc.perform(post("/api/v1/applications/" + appId + "/health/check")
            .header("Authorization", "Bearer " + userToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("DOWN"))
            .andExpect(jsonPath("$.httpStatus").doesNotExist());
    }

    @Test
    void getHealth_afterSuccessfulCheck_returnsUptime100() throws Exception {
        wireMock.stubFor(WireMock.get(WireMock.urlEqualTo("/health"))
            .willReturn(WireMock.aResponse().withStatus(200)));

        mockMvc.perform(post("/api/v1/applications/" + appId + "/health/check")
            .header("Authorization", "Bearer " + userToken));

        mockMvc.perform(get("/api/v1/applications/" + appId + "/health")
            .header("Authorization", "Bearer " + userToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.currentStatus").value("UP"))
            .andExpect(jsonPath("$.consecutiveFailures").value(0))
            .andExpect(jsonPath("$.uptime24h").value(100.0))
            .andExpect(jsonPath("$.totalChecks24h").value(1));
    }

    @Test
    void getHealth_neverChecked_returnsUnknown() throws Exception {
        mockMvc.perform(get("/api/v1/applications/" + appId + "/health")
            .header("Authorization", "Bearer " + userToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.currentStatus").value("UNKNOWN"))
            .andExpect(jsonPath("$.uptime24h").value(0.0))
            .andExpect(jsonPath("$.totalChecks24h").value(0));
    }

    @Test
    void getHistory_returnsPaginatedResults() throws Exception {
        wireMock.stubFor(WireMock.get(WireMock.urlEqualTo("/health"))
            .willReturn(WireMock.aResponse().withStatus(200)));

        mockMvc.perform(post("/api/v1/applications/" + appId + "/health/check")
            .header("Authorization", "Bearer " + userToken));
        mockMvc.perform(post("/api/v1/applications/" + appId + "/health/check")
            .header("Authorization", "Bearer " + userToken));

        mockMvc.perform(get("/api/v1/applications/" + appId + "/health/history")
            .header("Authorization", "Bearer " + userToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(2))
            .andExpect(jsonPath("$.content[0].status").value("UP"));
    }
}