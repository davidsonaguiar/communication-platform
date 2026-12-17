package com.davidsonaguiar.orderservice;

import com.davidsonaguiar.orderservice.domain.enums.OutboxStatus;
import com.davidsonaguiar.orderservice.domain.repository.EventSubscriptionRepository;
import com.davidsonaguiar.orderservice.domain.repository.OutboxEventRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class CommunicationMessageIntegrationTest {

    private static final String BASE_PATH = "/tmf-api/communicationManagement/v4/communicationMessage";

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private OutboxEventRepository outboxRepository;

    @Autowired
    private EventSubscriptionRepository subscriptionRepository;

    @Test
    void shouldCreateMessageWithIdempotencyAndPersistOutboxEvents() throws Exception {
        String idempotencyKey = "it-key-" + UUID.randomUUID();
        String payload = """
                {
                  "description": "Integration test",
                  "messageType": "email",
                  "subject": "Test Subject",
                  "content": "Test email content",
                  "receiver": [
                    { "id": "rec-1", "email": "teste@exemplo.com" }
                  ]
                }
                """;

        MvcResult firstCall = mockMvc.perform(post(BASE_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", idempotencyKey)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.state").value("initial"))
                .andReturn();

        JsonNode firstJson = jsonMapper.readTree(firstCall.getResponse().getContentAsString());
        UUID createdId = UUID.fromString(firstJson.get("id").asString());

        mockMvc.perform(post(BASE_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", idempotencyKey)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(createdId.toString()));

        long pendingEvents = outboxRepository.findAll().stream()
                .filter(e -> e.getAggregateId().equals(createdId) && e.getStatus() == OutboxStatus.PENDING)
                .count();
        assertThat(pendingEvents).isEqualTo(2);
    }

    @Test
    void shouldScheduleCancelAndDeleteMessageAccordingToStateRules() throws Exception {
        OffsetDateTime futureTime = OffsetDateTime.now(ZoneOffset.UTC).plusHours(2);
        String payload = """
                {
                  "messageType": "sms",
                  "content": "Scheduled message",
                  "scheduledSendTime": "%s",
                  "receiver": [
                    { "id": "rec-2", "phoneNumber": "+5582999991111" }
                  ]
                }
                """.formatted(futureTime);

        MvcResult result = mockMvc.perform(post(BASE_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.state").value("initial"))
                .andReturn();

        String id = jsonMapper.readTree(result.getResponse().getContentAsString()).get("id").asString();

        mockMvc.perform(delete(BASE_PATH + "/" + id))
                .andExpect(status().isConflict());

        mockMvc.perform(patch(BASE_PATH + "/" + id)
                        .contentType("application/merge-patch+json")
                        .content("""
                                { "state": "cancelled" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("cancelled"));

        mockMvc.perform(delete(BASE_PATH + "/" + id))
                .andExpect(status().isNoContent());

        mockMvc.perform(get(BASE_PATH + "/" + id))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldFilterFieldsAndReturnPaginationHeaders() throws Exception {
        mockMvc.perform(get(BASE_PATH)
                        .param("fields", "id,state")
                        .param("offset", "0")
                        .param("limit", "5"))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Total-Count"))
                .andExpect(header().exists("X-Result-Count"));
    }

    @Test
    void shouldRejectInvalidChannelPayloads() throws Exception {
        mockMvc.perform(post(BASE_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "messageType": "email",
                                  "content": "Email content",
                                  "receiver": [
                                    { "id": "receiver-1", "email": "receiver@example.com" }
                                  ]
                                }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post(BASE_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "messageType": "sms",
                                  "content": "SMS content",
                                  "receiver": [
                                    { "id": "receiver-1", "phoneNumber": "82999990000" }
                                  ]
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRegisterAndRemoveHubSubscription() throws Exception {
        MvcResult result = mockMvc.perform(post(
                                "/tmf-api/communicationManagement/v4/hub")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "callback": "http://callback.example.com/events",
                                  "query": "state=completed"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.callback").value("http://callback.example.com/events"))
                .andReturn();

        String subscriptionId = jsonMapper.readTree(result.getResponse().getContentAsString())
                .get("id")
                .asString();

        mockMvc.perform(delete("/tmf-api/communicationManagement/v4/hub/" + subscriptionId))
                .andExpect(status().isNoContent());
    }

    @Test
    void shouldRejectInvalidHubSubscriptionQuery() throws Exception {
        long subscriptionsBefore = subscriptionRepository.count();

        mockMvc.perform(post("/tmf-api/communicationManagement/v4/hub")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "callback": "http://callback.example.com/events",
                                  "query": "state=queued"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.reason").value("Invalid TMF681 Payload"));

        assertThat(subscriptionRepository.count()).isEqualTo(subscriptionsBefore);
    }
}