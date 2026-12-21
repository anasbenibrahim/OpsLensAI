package com.opslens.api.application.controller;

import com.opslens.api.application.dto.CreateApplicationRequest;
import com.opslens.api.auth.dto.LoginRequest;
import com.opslens.api.auth.dto.RegisterRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApplicationControllerIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    private String userToken;

    @BeforeEach
    void setup() throws Exception {
        // Register + login a fresh user
        var register = new RegisterRequest("it-user@opslens.ai", "Test@1234", "IT User");
        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(register)));

        var login = new LoginRequest("it-user@opslens.ai", "Test@1234");
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(login)))
            .andExpect(status().isOk())
            .andReturn();

        String body = result.getResponse().getContentAsString();
        userToken = objectMapper.readTree(body).get("accessToken").asText();
    }

    @Test
    void shouldCreateAndGetApplication() throws Exception {
        var req = new CreateApplicationRequest(
            "IT App", "https://it.example.com/health", "desc");

        MvcResult createResult = mockMvc.perform(post("/api/v1/applications")
                .header("Authorization", "Bearer " + userToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name").value("IT App"))
            .andExpect(jsonPath("$.active").value(true))
            .andReturn();

        long id = objectMapper.readTree(createResult.getResponse().getContentAsString())
            .get("id").asLong();

        mockMvc.perform(get("/api/v1/applications/" + id)
                .header("Authorization", "Bearer " + userToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(id));
    }

    @Test
    void shouldReturn401WithoutToken() throws Exception {
        mockMvc.perform(get("/api/v1/applications"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldReturn400OnInvalidUrl() throws Exception {
        var req = new CreateApplicationRequest("Bad URL App", "not-a-url", null);

        mockMvc.perform(post("/api/v1/applications")
                .header("Authorization", "Bearer " + userToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void shouldReturn409OnDuplicateName() throws Exception {
        var req = new CreateApplicationRequest(
            "Dup App", "https://dup.example.com/health", null);

        mockMvc.perform(post("/api/v1/applications")
                .header("Authorization", "Bearer " + userToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/applications")
                .header("Authorization", "Bearer " + userToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("DUPLICATE_RESOURCE"));
    }
}