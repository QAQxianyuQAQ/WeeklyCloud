package com.QAQxianyuQAQ.www.service;

import com.QAQxianyuQAQ.www.config.AppProperties;
import com.QAQxianyuQAQ.www.dto.PasswordResetRequested;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.util.UriComponentsBuilder;

@Component
public class PasswordResetMailListener {
    private static final Logger log = LoggerFactory.getLogger(PasswordResetMailListener.class);
    private final JavaMailSender mailSender;
    private final AppProperties properties;

    public PasswordResetMailListener(JavaMailSender mailSender, AppProperties properties) {
        this.mailSender = mailSender;
        this.properties = properties;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void send(PasswordResetRequested event) {
        if (!properties.mail().enabled()) return;
        String resetUrl = UriComponentsBuilder.fromUriString(properties.baseUrl())
                .path("/reset-password")
                .queryParam("token", event.token())
                .build().encode().toUriString();
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(properties.mail().from());
        message.setTo(event.email());
        message.setSubject("SACC 周报系统密码重置");
        message.setText(event.name() + "，你好：\n\n请在 30 分钟内通过以下链接重置密码：\n"
                + resetUrl + "\n\n如果不是你发起的请求，请忽略本邮件。");
        try {
            mailSender.send(message);
        } catch (MailException exception) {
            log.error("Password reset mail delivery failed after token creation", exception);
        }
    }
}
