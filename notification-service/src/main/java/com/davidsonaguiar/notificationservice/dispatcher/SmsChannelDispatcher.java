package com.davidsonaguiar.notificationservice.dispatcher;

import com.davidsonaguiar.common.tmf681.dto.Receiver;
import com.davidsonaguiar.common.tmf681.enums.MessageType;
import com.davidsonaguiar.common.tmf681.event.CommunicationDispatchEvent;
import com.davidsonaguiar.notificationservice.dispatcher.sms.SmsGatewayClient;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.List;

@Component
@RequiredArgsConstructor
public class SmsChannelDispatcher implements ChannelDispatcher {

    private final SmsGatewayClient smsGatewayClient;

    @Value("${app.sms.sender-id:TMF681}")
    private String defaultSenderId;

    @Override
    public MessageType supportedType() {
        return MessageType.SMS;
    }

    @Override
    public void dispatch(CommunicationDispatchEvent event) {
        List<Receiver> validReceivers = event.receivers().stream()
                .filter(r -> StringUtils.hasText(r.phoneNumber()))
                .toList();

        if (validReceivers.isEmpty()) {
            throw new IllegalArgumentException("Nenhum destinatário possui phoneNumber válido para envio de SMS.");
        }

        String from = (event.sender() != null && StringUtils.hasText(event.sender().phoneNumber()))
                ? event.sender().phoneNumber()
                : defaultSenderId;

        for (Receiver receiver : validReceivers) {
            smsGatewayClient.sendSms(
                    event.communicationMessageId(),
                    from,
                    receiver.phoneNumber(),
                    receiver.name(),
                    event.content()
            );
        }
    }
}