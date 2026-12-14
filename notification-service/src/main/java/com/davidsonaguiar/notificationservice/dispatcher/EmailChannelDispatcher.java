package com.davidsonaguiar.notificationservice.dispatcher;

import com.davidsonaguiar.common.tmf681.dto.AttachmentRefOrValue;
import com.davidsonaguiar.common.tmf681.dto.Receiver;
import com.davidsonaguiar.common.tmf681.enums.MessageType;
import com.davidsonaguiar.common.tmf681.event.CommunicationDispatchEvent;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class EmailChannelDispatcher implements ChannelDispatcher {

    private final JavaMailSender mailSender;
    private final RestClient.Builder restClientBuilder;

    @Override
    public MessageType supportedType() {
        return MessageType.EMAIL;
    }

    @Override
    public void dispatch(CommunicationDispatchEvent event) {
        List<Receiver> receivers = event.receivers();
        String[] toAddresses = receivers.stream()
                .map(Receiver::email)
                .filter(StringUtils::hasText)
                .toArray(String[]::new);

        if (toAddresses.length == 0) {
            throw new IllegalArgumentException("Nenhum destinatário possui e-mail válido.");
        }

        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            boolean hasAttachments = event.attachments() != null && !event.attachments().isEmpty();

            MimeMessageHelper helper = new MimeMessageHelper(
                    mimeMessage,
                    hasAttachments,
                    StandardCharsets.UTF_8.name()
            );

            String from = (event.sender() != null && StringUtils.hasText(event.sender().email()))
                    ? event.sender().email()
                    : "no-reply@tmf681-platform.local";

            helper.setFrom(from);
            helper.setTo(toAddresses);
            helper.setSubject(StringUtils.hasText(event.subject()) ? event.subject() : "(Sem assunto)");
            helper.setText(event.content(), false);

            if (hasAttachments) {
                for (AttachmentRefOrValue attachment : event.attachments()) {
                    attachFile(helper, attachment);
                }
            }

            mailSender.send(mimeMessage);
            log.info("E-mail enviado com sucesso | communicationMessageId={} | destinatários={} | anexos={}",
                    event.communicationMessageId(), toAddresses.length, hasAttachments ? event.attachments().size() : 0);

        } catch (MessagingException ex) {
            throw new IllegalStateException("Falha ao construir MimeMessage para envio SMTP", ex);
        }
    }

    private void attachFile(MimeMessageHelper helper, AttachmentRefOrValue attachment) throws MessagingException {
        String filename = StringUtils.hasText(attachment.name()) ? attachment.name() : "anexo.bin";
        String contentType = StringUtils.hasText(attachment.mimeType())
                ? attachment.mimeType()
                : "application/octet-stream";

        byte[] fileBytes = resolveBytes(attachment);
        helper.addAttachment(filename, new ByteArrayResource(fileBytes), contentType);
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