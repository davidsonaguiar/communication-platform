package com.davidsonaguiar.notificationservice.dispatcher;

import com.davidsonaguiar.common.tmf681.dto.Receiver;
import com.davidsonaguiar.common.tmf681.enums.MessageType;
import com.davidsonaguiar.common.tmf681.event.CommunicationDispatchEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Slf4j
@Component
@RequiredArgsConstructor
public class EmailChannelDispatcher implements ChannelDispatcher {

    private final JavaMailSender mailSender;

    @Override
    public MessageType supportedType() {
        return MessageType.EMAIL;
    }

    @Override
    public void dispatch(CommunicationDispatchEvent event) {
        String fromAddress = (event.sender() != null && StringUtils.hasText(event.sender().email()))
                ? event.sender().email()
                : "no-reply@communication-platform.local";

        String[] recipients = event.receivers().stream()
                .map(Receiver::email)
                .filter(StringUtils::hasText)
                .toArray(String[]::new);

        SimpleMailMessage mail = new SimpleMailMessage();
        mail.setFrom(fromAddress);
        mail.setTo(recipients);
        mail.setSubject(event.subject());
        mail.setText(event.content());

        mailSender.send(mail);

        log.info("[MAILPIT] E-mail enviado com sucesso | communicationMessageId={} | para={}",
                event.communicationMessageId(), String.join(", ", recipients));
    }
}