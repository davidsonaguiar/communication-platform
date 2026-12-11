package com.davidsonaguiar.notificationservice.dispatcher;

import com.davidsonaguiar.common.tmf681.enums.MessageType;
import com.davidsonaguiar.common.tmf681.event.CommunicationDispatchEvent;

public interface ChannelDispatcher {
    MessageType supportedType();
    void dispatch(CommunicationDispatchEvent event);
}