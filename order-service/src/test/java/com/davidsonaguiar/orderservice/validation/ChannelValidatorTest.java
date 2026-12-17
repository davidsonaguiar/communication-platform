package com.davidsonaguiar.orderservice.validation;

import com.davidsonaguiar.common.tmf681.dto.CommunicationMessageRequest;
import com.davidsonaguiar.common.tmf681.dto.Receiver;
import com.davidsonaguiar.common.tmf681.enums.MessageType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ChannelValidatorTest {

    private ChannelValidator validator;

    @BeforeEach
    void setUp() {
        validator = new ChannelValidator();
    }

    @Test
    void shouldRejectEmailWithoutSubject() {
        CommunicationMessageRequest request = emailRequest(null, "receiver@example.com");

        assertThatThrownBy(() -> validator.validate(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("subject");
    }

    @Test
    void shouldRejectEmailReceiverWithoutEmailAddress() {
        CommunicationMessageRequest request = emailRequest("Welcome", null);

        assertThatThrownBy(() -> validator.validate(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("email");
    }

    @Test
    void shouldAcceptValidEmailRequest() {
        CommunicationMessageRequest request = emailRequest("Welcome", "receiver@example.com");

        assertThatCode(() -> validator.validate(request)).doesNotThrowAnyException();
    }

    @Test
    void shouldAcceptE164PhoneNumber() {
        CommunicationMessageRequest request = smsRequest("+5582999990000");

        assertThatCode(() -> validator.validate(request)).doesNotThrowAnyException();
    }

    @Test
    void shouldRejectInvalidPhoneNumbers() {
        for (String phoneNumber : List.of("", "82999990000", "+123", "+012345678")) {
            CommunicationMessageRequest request = smsRequest(phoneNumber);

            assertThatThrownBy(() -> validator.validate(request))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("E.164");
        }
    }

    private CommunicationMessageRequest emailRequest(String subject, String email) {
        return new CommunicationMessageRequest(
                null,
                MessageType.EMAIL,
                null,
                subject,
                "Email content",
                null,
                null,
                List.of(new Receiver("receiver-1", "Receiver", email, null)),
                null,
                null,
                null,
                null
        );
    }

    private CommunicationMessageRequest smsRequest(String phoneNumber) {
        return new CommunicationMessageRequest(
                null,
                MessageType.SMS,
                null,
                null,
                "SMS content",
                null,
                null,
                List.of(new Receiver("receiver-1", "Receiver", null, phoneNumber)),
                null,
                null,
                null,
                null
        );
    }
}
