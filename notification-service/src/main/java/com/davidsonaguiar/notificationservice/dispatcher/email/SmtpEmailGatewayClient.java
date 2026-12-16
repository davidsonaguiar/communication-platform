package com.davidsonaguiar.notificationservice.dispatcher.email;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.email.provider", havingValue = "smtp", matchIfMissing = true)
public class SmtpEmailGatewayClient implements EmailGatewayClient {

    private final JavaMailSender mailSender;

    @Override
    public void sendEmail(
            UUID communicationMessageId,
            String from,
            String[] to,
            String subject,
            String body,
            List<EmailAttachment> attachments) {

        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            boolean hasAttachments = attachments != null && !attachments.isEmpty();

            MimeMessageHelper helper = new MimeMessageHelper(
                    mimeMessage,
                    hasAttachments,
                    StandardCharsets.UTF_8.name()
            );

            helper.setFrom(from);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(body, false);

            if (hasAttachments) {
                for (EmailAttachment attachment : attachments) {
                    helper.addAttachment(
                            attachment.filename(),
                            new ByteArrayResource(attachment.content()),
                            attachment.contentType()
                    );
                }
            }

            mailSender.send(mimeMessage);
            log.info("[SMTP-EMAIL] E-mail enviado com sucesso | communicationMessageId={} | destinatários={} | anexos={}",
                    communicationMessageId, to.length, hasAttachments ? attachments.size() : 0);

        } catch (MessagingException ex) {
            throw new IllegalStateException("Falha ao construir MimeMessage para envio SMTP", ex);
        }
    }
}