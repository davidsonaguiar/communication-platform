package com.davidsonaguiar.notificationservice.dispatcher;

import com.davidsonaguiar.common.tmf681.dto.Receiver;
import com.davidsonaguiar.common.tmf681.enums.MessageType;
import com.davidsonaguiar.common.tmf681.event.CommunicationDispatchEvent;
import com.davidsonaguiar.notificationservice.dispatcher.sms.SmsGatewayClient;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class SmsChannelDispatcherTest {

    @Test
    void shouldSendSmsToEveryReceiverWithPhoneNumber() {
        SmsGatewayClient gateway = mock(SmsGatewayClient.class);
        SmsChannelDispatcher dispatcher = new SmsChannelDispatcher(gateway);
        ReflectionTestUtils.setField(dispatcher, "defaultSenderId", "TMF681");
        UUID messageId = UUID.randomUUID();

        dispatcher.dispatch(event(messageId, List.of(
                new Receiver("1", "First", null, "+5582999990000"),
                new Receiver("2", "Second", null, "+5582999990001")
        )));

        verify(gateway).sendSms(messageId, "TMF681", "+5582999990000", "First", "SMS content");
        verify(gateway).sendSms(messageId, "TMF681", "+5582999990001", "Second", "SMS content");
    }

    @Test
    void shouldRejectDispatchWithoutValidReceiver() {
        SmsGatewayClient gateway = mock(SmsGatewayClient.class);
        SmsChannelDispatcher dispatcher = new SmsChannelDispatcher(gateway);

        assertThatThrownBy(() -> dispatcher.dispatch(event(
                UUID.randomUUID(),
                List.of(new Receiver("1", "Receiver", null, null))
        ))).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("phoneNumber");

        verifyNoInteractions(gateway);
    }

    private CommunicationDispatchEvent event(UUID messageId, List<Receiver> receivers) {
        return new CommunicationDispatchEvent(
                UUID.randomUUID(),
                "CommunicationDispatchCommand",
                messageId,
                MessageType.SMS,
                null,
                "SMS content",
                null,
                receivers,
                List.of(),
                List.of(),
                OffsetDateTime.now(ZoneOffset.UTC)
        );
    }
}
