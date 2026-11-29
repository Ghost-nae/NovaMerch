package com.Nova.Merch.Notification.Service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Service
@ConditionalOnProperty(
        prefix = "notifications.email",
        name = "enabled",
        havingValue = "true"
)
public class MerchantInvitationEmailSender {

    private final JavaMailSender mailSender;
    private final OutboxPayloadEncryptionService encryptionService;
    private final String setupUrl;

    public MerchantInvitationEmailSender(
            JavaMailSender mailSender,
            OutboxPayloadEncryptionService encryptionService,
            @Value("${onboarding.setup-url:}") String setupUrl
    ) {
        this.mailSender = mailSender;
        this.encryptionService = encryptionService;
        this.setupUrl = setupUrl;
    }

    public void sendInvitation(String recipient, String subject, String encryptedPayload) {
        if (setupUrl == null || setupUrl.isBlank()) {
            throw new IllegalStateException("Merchant setup URL is not configured");
        }

        String rawToken = encryptionService.decrypt(encryptedPayload);
        String separator = setupUrl.contains("?") ? "&" : "?";
        String setupLink = setupUrl + separator + "token="
                + URLEncoder.encode(rawToken, StandardCharsets.UTF_8);

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(
                    message,
                    false,
                    StandardCharsets.UTF_8.name()
            );
            helper.setTo(recipient);
            helper.setSubject(subject);
            helper.setText(
                    "<p>Welcome to NovaMerch.</p>"
                            + "<p>Your merchant account has been created. "
                            + "Use the secure link below to choose your password and activate your account.</p>"
                            + "<p><a href=\"" + HtmlUtils.htmlEscape(setupLink) + "\">Complete account setup</a></p>"
                            + "<p>This link expires after 24 hours. If you did not expect this invitation, "
                            + "you can ignore this email.</p>",
                    true
            );
            mailSender.send(message);
        } catch (MessagingException exception) {
            throw new IllegalStateException("Unable to prepare merchant invitation email", exception);
        }
    }
}
