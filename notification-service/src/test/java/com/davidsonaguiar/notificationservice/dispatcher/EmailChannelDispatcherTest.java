package com.davidsonaguiar.notificationservice.dispatcher;

import com.davidsonaguiar.common.tmf681.dto.AttachmentRefOrValue;
import com.davidsonaguiar.common.tmf681.dto.Receiver;
import com.davidsonaguiar.common.tmf681.dto.Sender;
import com.davidsonaguiar.common.tmf681.enums.MessageType;
import com.davidsonaguiar.common.tmf681.event.CommunicationDispatchEvent;
import com.davidsonaguiar.notificationservice.dispatcher.email.EmailGatewayClient;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClient;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class EmailChannelDispatcherTest {

    @Test
    void shouldSendEmailWithBase64Attachment() {
        EmailGatewayClient gateway = mock(EmailGatewayClient.class);
        EmailChannelDispatcher dispatcher = new EmailChannelDispatcher(gateway, RestClient.builder());
        ReflectionTestUtils.setField(dispatcher, "defaultFrom", "no-reply@example.com");
        UUID messageId = UUID.randomUUID();
        byte[] expectedContent = "TMF681 attachment".getBytes();

        dispatcher.dispatch(new CommunicationDispatchEvent(
                UUID.randomUUID(),
                "CommunicationDispatchCommand",
                messageId,
                MessageType.EMAIL,
                "Welcome",
                "Email content",
                new Sender("sender", "Sender", "sender@example.com", null),
                List.of(new Receiver("receiver", "Receiver", "receiver@example.com", null)),
                List.of(),
                List.of(new AttachmentRefOrValue(
                        null, null, "welcome.txt", null, null, "text/plain",
                        Base64.getEncoder().encodeToString(expectedContent), null, null
                )),
                OffsetDateTime.now(ZoneOffset.UTC)
        ));

        org.mockito.ArgumentCaptor<List<EmailGatewayClient.EmailAttachment>> attachmentsCaptor =
                org.mockito.ArgumentCaptor.forClass(List.class);
        verify(gateway).sendEmail(
                eq(messageId),
                eq("sender@example.com"),
                any(String[].class),
                eq("Welcome"),
                eq("Email content"),
                attachmentsCaptor.capture()
        );
        assertThat(attachmentsCaptor.getValue()).hasSize(1);
        assertThat(attachmentsCaptor.getValue().getFirst().filename()).isEqualTo("welcome.txt");
        assertThat(attachmentsCaptor.getValue().getFirst().content()).isEqualTo(expectedContent);
    }

    @Test
    void shouldRejectEmailWithoutValidReceiver() {
        EmailGatewayClient gateway = mock(EmailGatewayClient.class);
        EmailChannelDispatcher dispatcher = new EmailChannelDispatcher(gateway, RestClient.builder());
        ReflectionTestUtils.setField(dispatcher, "defaultFrom", "no-reply@example.com");

        assertThatThrownBy(() -> dispatcher.dispatch(new CommunicationDispatchEvent(
                UUID.randomUUID(),
                "CommunicationDispatchCommand",
                UUID.randomUUID(),
                MessageType.EMAIL,
                "Subject",
                "Content",
                null,
                List.of(new Receiver("receiver", "Receiver", null, null)),
                List.of(),
                List.of(),
                OffsetDateTime.now(ZoneOffset.UTC)
        ))).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("e-mail");

        verifyNoInteractions(gateway);
    }
}
