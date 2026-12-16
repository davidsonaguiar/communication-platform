package com.davidsonaguiar.notificationservice.dispatcher.sms;

import java.util.UUID;

public interface SmsGatewayClient {
    void sendSms(UUID communicationMessageId, String from, String to, String recipientName, String text);
}