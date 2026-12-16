package com.davidsonaguiar.notificationservice.dispatcher.email;

import java.util.List;
import java.util.UUID;

public interface EmailGatewayClient {

    void sendEmail(
            UUID communicationMessageId,
            String from,
            String[] to,
            String subject,
            String body,
            List<EmailAttachment> attachments
    );

    record EmailAttachment(
            String filename,
            String contentType,
            byte[] content
    ) {}
}