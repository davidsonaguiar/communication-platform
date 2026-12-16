package com.davidsonaguiar.notificationservice.dispatcher.sms;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;
import java.util.UUID;

@Slf4j
@Component
@ConditionalOnProperty(name = "app.sms.provider", havingValue = "mock", matchIfMissing = true)
public class MockSmsGatewayClient implements SmsGatewayClient {

    private final RestClient restClient;

    public MockSmsGatewayClient(
            RestClient.Builder restClientBuilder,
            @Value("${app.sms.gateway-url:http://localhost:1080}") String gatewayUrl) {
        this.restClient = restClientBuilder.baseUrl(gatewayUrl).build();
    }

    @Override
    public void sendSms(UUID communicationMessageId, String from, String to, String recipientName, String text) {
        Map<String, Object> payload = Map.of(
                "messageId", communicationMessageId.toString(),
                "from", from,
                "to", to,
                "recipientName", recipientName != null ? recipientName : "",
                "text", text
        );

        restClient.post()
                .uri("/v1/sms/messages")
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .toBodilessEntity();

        log.info("[MOCK-SMS] SMS enviado ao gateway | communicationMessageId={} | to={}",
                communicationMessageId, to);
    }
}