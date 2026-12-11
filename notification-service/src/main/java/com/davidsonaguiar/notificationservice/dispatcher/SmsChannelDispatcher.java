package com.davidsonaguiar.notificationservice.dispatcher;

import com.davidsonaguiar.common.tmf681.dto.Receiver;
import com.davidsonaguiar.common.tmf681.enums.MessageType;
import com.davidsonaguiar.common.tmf681.event.CommunicationDispatchEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class SmsChannelDispatcher implements ChannelDispatcher {

    @Override
    public MessageType supportedType() {
        return MessageType.SMS;
    }

    @Override
    public void dispatch(CommunicationDispatchEvent event) {
        for (Receiver receiver : event.receivers()) {
            log.info("[SMS-GATEWAY] SMS enviado para {} | communicationMessageId={} | conteúdo=\"{}\"",
                    receiver.phoneNumber(), event.communicationMessageId(), event.content());
        }
    }
}