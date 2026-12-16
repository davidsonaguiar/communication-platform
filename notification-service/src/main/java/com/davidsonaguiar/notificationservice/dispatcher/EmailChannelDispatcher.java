package com.davidsonaguiar.notificationservice.dispatcher;

import com.davidsonaguiar.common.tmf681.dto.AttachmentRefOrValue;
import com.davidsonaguiar.common.tmf681.dto.Receiver;
import com.davidsonaguiar.common.tmf681.enums.MessageType;
import com.davidsonaguiar.common.tmf681.event.CommunicationDispatchEvent;
import com.davidsonaguiar.notificationservice.dispatcher.email.EmailGatewayClient;
import com.davidsonaguiar.notificationservice.dispatcher.email.EmailGatewayClient.EmailAttachment;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.util.Base64;
import java.util.Collections;
import java.util.List;

@Component
@RequiredArgsConstructor
public class EmailChannelDispatcher implements ChannelDispatcher {

    private final EmailGatewayClient emailGatewayClient;
    private final RestClient.Builder restClientBuilder;

    @Value("${app.email.default-from:no-reply@tmf681-platform.local}")
    private String defaultFrom;

    @Override
    public MessageType supportedType() {
        return MessageType.EMAIL;
    }

    @Override
    public void dispatch(CommunicationDispatchEvent event) {
        String[] toAddresses = event.receivers().stream()
                .map(Receiver::email)
                .filter(StringUtils::hasText)
                .toArray(String[]::new);

        if (toAddresses.length == 0) {
            throw new IllegalArgumentException("Nenhum destinatário possui e-mail válido.");
        }

        String from = (event.sender() != null && StringUtils.hasText(event.sender().email()))
                ? event.sender().email()
                : defaultFrom;

        String subject = StringUtils.hasText(event.subject()) ? event.subject() : "(Sem assunto)";
        List<EmailAttachment> resolvedAttachments = resolveAttachments(event.attachments());

        emailGatewayClient.sendEmail(
                event.communicationMessageId(),
                from,
                toAddresses,
                subject,
                event.content(),
                resolvedAttachments
        );
    }

    private List<EmailAttachment> resolveAttachments(List<AttachmentRefOrValue> attachments) {
        if (attachments == null || attachments.isEmpty()) {
            return Collections.emptyList();
        }

        return attachments.stream()
                .map(att -> {
                    String filename = StringUtils.hasText(att.name()) ? att.name() : "anexo.bin";
                    String contentType = StringUtils.hasText(att.mimeType())
                            ? att.mimeType()
                            : "application/octet-stream";
                    byte[] bytes = resolveBytes(att);
                    return new EmailAttachment(filename, contentType, bytes);
                })
                .toList();
    }

    private byte[] resolveBytes(AttachmentRefOrValue attachment) {
        if (StringUtils.hasText(attachment.content())) {
            String cleanBase64 = attachment.content().contains(",")
                    ? attachment.content().substring(attachment.content().indexOf(',') + 1)
                    : attachment.content();
            return Base64.getDecoder().decode(cleanBase64.trim());
        }

        if (StringUtils.hasText(attachment.url())) {
            byte[] downloaded = restClientBuilder.build()
                    .get()
                    .uri(attachment.url())
                    .retrieve()
                    .body(byte[].class);

            if (downloaded == null || downloaded.length == 0) {
                throw new IllegalArgumentException("Não foi possível baixar o anexo da URL: " + attachment.url());
            }
            return downloaded;
        }

        throw new IllegalArgumentException("Anexo '" + attachment.name() + "' deve informar 'content' (Base64) ou 'url'.");
    }
}