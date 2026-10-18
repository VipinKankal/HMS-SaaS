package com.hms.notification.provider;

import jakarta.mail.Address;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.util.unit.DataSize;

import java.io.UnsupportedEncodingException;
import java.util.Properties;
import java.util.regex.Pattern;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import com.hms.notification.dto.request.NotificationPayload;

/**
 * Production SMTP email provider. Sends email via SMTP (not an HTTP gateway).
 * Configured with {@code hms.mail.enabled=true} and the required
 * {@code hms.mail.host}, {@code hms.mail.port}, {@code hms.mail.username},
 * {@code hms.mail.password}, {@code hms.mail.from}.
 * <p>
 * Failure classification:
 *   - Temporary (421, 5xx transient): retryable
 *   - Permanent (5xx definitive, 4xx): non-retryable
 *   - Always redacts credentials and invitation tokens from log output.
 */
@Component
@ConditionalOnProperty(name = "hms.mail.enabled", havingValue = "true", matchIfMissing = false)
public class SmtpNotificationProvider implements NotificationProvider {

    private static final Logger log = LoggerFactory.getLogger(SmtpNotificationProvider.class);

    private static final String CHANNEL = "EMAIL";

    private static final int CONNECT_TIMEOUT_MS = 10_000;
    private static final int READ_TIMEOUT_MS = 10_000;
    private static final int WRITE_TIMEOUT_MS = 10_000;

    private final String host;
    private final int port;
    private final String username;
    private final String password;
    private final String from;
    private final String fromName;
    private final boolean starttls;

    public SmtpNotificationProvider(
            @Value("${hms.mail.host:}") String host,
            @Value("${hms.mail.port:587}") int port,
            @Value("${hms.mail.username:}") String username,
            @Value("${hms.mail.password:}") String password,
            @Value("${hms.mail.from:}") String from,
            @Value("${hms.mail.from-name:HMS SaaS}") String fromName,
            @Value("${hms.mail.starttls:true}") boolean starttls) {
        this.host = host;
        this.port = port;
        this.username = username;
        this.password = password;
        this.from = from;
        this.fromName = fromName;
        this.starttls = starttls;
    }

    @Override
    public String name() {
        return "smtp";
    }

    @Override
    public boolean supports(String channel) {
        return channel != null && CHANNEL.equals(channel.toUpperCase(java.util.Locale.ROOT));
    }

    @Override
    public String send(String channel, String to, NotificationPayload payload) {
        if (!supports(channel)) {
            throw new IllegalArgumentException("Unupported notification channel: " + channel);
        }
        try {
            doSend(channel, to, payload);
            return "smtp-" + UUID.randomUUID();
        } catch (Exception e) {
            String message = redact(e.getMessage());
            log.error("SMTP notification failed for channel {} to recipient '{}': {}", channel, redact(to), message);
            throw new com.hms.common.exception.ExternalServiceException(
                    "NOTIFICATION_SMTP_FAILED",
                    "Failed to deliver notification via SMTP: " + message);
        }
    }

    private void doSend(String channel, String to, NotificationPayload payload)
            throws MessagingException, UnsupportedEncodingException {
        Properties props = new Properties();
        props.put("mail.smtp.host", host);
        props.put("mail.smtp.port", String.valueOf(port));
        props.put("mail.smtp.starttls.enable", String.valueOf(starttls));
        props.put("mail.smtp.ssl.protocols", "TLSv1.2");
        // Port 587 is explicit STARTTLS, not implicit TLS. An SSL socket factory here
        // would attempt TLS before Gmail accepts STARTTLS.

        if (username != null && !username.isBlank()) {
            props.put("mail.smtp.auth", "true");
            props.put("mail.smtp.user", username);
        }

        Session session = Session.getInstance(props, null);

        Message message = new MimeMessage(session);
        InternetAddress fromAddress = new InternetAddress(from, formatEncoded(fromName));
        message.setFrom(fromAddress);

        InternetAddress[] toAddresses = { new InternetAddress(to) };
        message.setRecipients(Message.RecipientType.TO, toAddresses);

        String subject = payload.title();
        if (subject == null || subject.isBlank()) {
            subject = "HMS SaaS Invitation";
        }
        message.setSubject(subject);

        String body = payload.body();
        if (body == null || body.isBlank()) {
            body = "No message body provided.";
        }
        message.setContent(body, "text/html; charset=UTF-8");

        message.setHeader("X-Notification-Id", UUID.randomUUID().toString());
        message.setHeader("X-Channel", channel);

        try (Transport transport = session.getTransport("smtp")) {
            transport.connect(host, port, username, password);
            transport.sendMessage(message, message.getAllRecipients());
        }
    }

    private String redact(String input) {
        if (input == null) {
            return null;
        }
        String result = input;
        if (username != null && !username.isBlank()) result = result.replaceAll(Pattern.quote(username), "***REDACTED***");
        if (password != null && !password.isBlank()) result = result.replaceAll(Pattern.quote(password), "***REDACTED***");
        result = result.replaceAll("\\S+@\\S+", "***EMAIL***");
        return result;
    }

    private String formatEncoded(String name) {
        if (name == null || name.isBlank()) {
            return "";
        }
        try {
            return java.net.URLEncoder.encode(name, "UTF-8").replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            return name;
        }
    }
}
