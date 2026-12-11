package com.davidsonaguiar.orderservice.validation;

import com.davidsonaguiar.common.tmf681.dto.CommunicationMessageRequest;
import com.davidsonaguiar.common.tmf681.dto.Receiver;
import com.davidsonaguiar.common.tmf681.enums.MessageType;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.regex.Pattern;

@Component
public class ChannelValidator {

    private static final Pattern E164_PHONE_PATTERN = Pattern.compile("^\\+[1-9]\\d{7,14}$");

    public void validate(CommunicationMessageRequest request) {
        if (request.messageType() == MessageType.EMAIL) {
            validateEmail(request);
        } else if (request.messageType() == MessageType.SMS) {
            validateSms(request);
        }
    }

    private void validateEmail(CommunicationMessageRequest request) {
        if (!StringUtils.hasText(request.subject())) {
            throw new IllegalArgumentException("O campo 'subject' é obrigatório quando messageType = email");
        }
        for (Receiver receiver : request.receiver()) {
            if (!StringUtils.hasText(receiver.email())) {
                throw new IllegalArgumentException("Todos os destinatários (receiver) devem informar 'email' para disparos de e-mail");
            }
        }
    }

    private void validateSms(CommunicationMessageRequest request) {
        for (Receiver receiver : request.receiver()) {
            if (!StringUtils.hasText(receiver.phoneNumber()) || !E164_PHONE_PATTERN.matcher(receiver.phoneNumber()).matches()) {
                throw new IllegalArgumentException("Destinatário deve informar 'phoneNumber' no padrão internacional E.164 (ex: +5582999990000)");
            }
        }
    }
}