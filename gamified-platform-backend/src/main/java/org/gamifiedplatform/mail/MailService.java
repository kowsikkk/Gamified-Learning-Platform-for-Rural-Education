package org.gamifiedplatform.mail;

import lombok.extern.slf4j.Slf4j;
import org.gamifiedplatform.config.SecurityConfig;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Transactional email delivery service supporting Brevo HTTPS API (for Render Free,
 * where outbound SMTP ports are blocked) and optional SMTP fallback for local development.
 * Never logs API keys, raw activation tokens, or token-bearing URLs.
 */
@Service
@Slf4j
public class MailService {

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final RestTemplate restTemplate;

    @Value("${app.frontend-url:" + SecurityConfig.DEFAULT_PRODUCTION_FRONTEND_ORIGIN + "}")
    private String frontendUrl;

    @Value("${app.parent-token.expiry-hours:24}")
    private int expiryHours;

    @Value("${app.mail.provider:brevo}")
    private String mailProvider;

    @Value("${app.mail.from-email:}")
    private String fromEmail;

    @Value("${app.mail.from-name:EduQuest}")
    private String fromName;

    @Value("${brevo.api-key:}")
    private String brevoApiKey;

    @Value("${brevo.api-url:https://api.brevo.com/v3/smtp/email}")
    private String brevoApiUrl;

    public MailService(ObjectProvider<JavaMailSender> mailSenderProvider,
                       RestTemplateBuilder restTemplateBuilder,
                       @Value("${brevo.timeout-ms:10000}") long brevoTimeoutMs) {
        this.mailSenderProvider = mailSenderProvider;
        long timeout = Math.max(1000L, brevoTimeoutMs);
        this.restTemplate = restTemplateBuilder
                .setConnectTimeout(Duration.ofMillis(Math.min(5000L, timeout)))
                .setReadTimeout(Duration.ofMillis(timeout))
                .build();
    }

    public void sendParentActivationLink(String toEmail, String parentName, String studentName, String rawToken) {
        String activationUrl = buildFrontendUrl("/activate-parent?token=" + rawToken);
        String safeParentName = fallbackName(parentName, "Parent");
        String safeStudentName = fallbackName(studentName, "your child");
        String subject = "Activate Your Parent Account - EduQuest";

        String textContent =
            "Dear " + safeParentName + ",\n\n" +
            "Your child (" + safeStudentName + ") registered on EduQuest – Gamified Learning Platform.\n\n" +
            "Please activate your parent account and set your own secure password using this one-time link (expires in " + expiryHours + " hours):\n" +
            activationUrl + "\n\n" +
            "If you did not expect this email, you may safely ignore it.\n\n" +
            "Regards,\nEduQuest Team";

        String htmlContent =
            "<p>Dear " + escapeHtml(safeParentName) + ",</p>" +
            "<p>Your child (<strong>" + escapeHtml(safeStudentName) + "</strong>) registered on EduQuest – Gamified Learning Platform.</p>" +
            "<p>Please activate your parent account and set your own secure password using this one-time link (expires in " + expiryHours + " hours):</p>" +
            "<p><a href=\"" + escapeHtml(activationUrl) + "\">Activate Parent Account</a></p>" +
            "<p>If you did not expect this email, you may safely ignore it.</p>" +
            "<p>Regards,<br/>EduQuest Team</p>";

        dispatchEmail(toEmail, safeParentName, subject, textContent, htmlContent);
    }

    public void sendParentChildLinkVerification(String toEmail, String parentName, String studentName, String rawToken) {
        String verifyUrl = buildFrontendUrl("/activate-parent?mode=link&token=" + rawToken);
        String safeParentName = fallbackName(parentName, "Parent");
        String safeStudentName = fallbackName(studentName, "a new student");
        String subject = "Verify Additional Child Link - EduQuest";

        String textContent =
            "Dear " + safeParentName + ",\n\n" +
            "A new student account (" + safeStudentName + ") requested to link to your existing EduQuest parent account.\n\n" +
            "To approve and link this child to your parent dashboard, click this one-time verification link (expires in " + expiryHours + " hours):\n" +
            verifyUrl + "\n\n" +
            "If you did not authorize this request, do not click the link.\n\n" +
            "Regards,\nEduQuest Team";

        String htmlContent =
            "<p>Dear " + escapeHtml(safeParentName) + ",</p>" +
            "<p>A new student account (<strong>" + escapeHtml(safeStudentName) + "</strong>) requested to link to your existing EduQuest parent account.</p>" +
            "<p>To approve and link this child to your parent dashboard, click this one-time verification link (expires in " + expiryHours + " hours):</p>" +
            "<p><a href=\"" + escapeHtml(verifyUrl) + "\">Verify Child Link</a></p>" +
            "<p>If you did not authorize this request, do not click the link.</p>" +
            "<p>Regards,<br/>EduQuest Team</p>";

        dispatchEmail(toEmail, safeParentName, subject, textContent, htmlContent);
    }

    private void dispatchEmail(String toEmail, String toName, String subject, String textContent, String htmlContent) {
        String mode = mailProvider == null ? "brevo" : mailProvider.trim().toLowerCase();
        if ("smtp".equals(mode)) {
            sendViaSmtp(toEmail, subject, textContent);
            return;
        }
        sendViaBrevo(toEmail, toName, subject, textContent, htmlContent);
    }

    private void sendViaBrevo(String toEmail, String toName, String subject, String textContent, String htmlContent) {
        if (brevoApiKey == null || brevoApiKey.isBlank()) {
            throw new IllegalStateException("BREVO_API_KEY is not configured.");
        }
        if (fromEmail == null || fromEmail.isBlank()) {
            throw new IllegalStateException("APP_MAIL_FROM_EMAIL is not configured.");
        }
        if (toEmail == null || toEmail.isBlank()) {
            throw new IllegalArgumentException("Recipient email address is required.");
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));
        headers.set("api-key", brevoApiKey.trim());

        Map<String, Object> payload = Map.of(
            "sender", Map.of(
                "name", (fromName == null || fromName.isBlank()) ? "EduQuest" : fromName.trim(),
                "email", fromEmail.trim()
            ),
            "to", List.of(Map.of(
                "email", toEmail.trim(),
                "name", fallbackName(toName, "Parent")
            )),
            "subject", subject,
            "textContent", textContent,
            "htmlContent", htmlContent
        );

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(payload, headers);
        try {
            ResponseEntity<String> response = restTemplate.postForEntity(brevoApiUrl.trim(), entity, String.class);
            if (!response.getStatusCode().is2xxSuccessful()) {
                log.error("Brevo email API returned HTTP status {} for subject '{}'.",
                    response.getStatusCode().value(), subject);
                throw new IllegalStateException("Brevo email API returned HTTP " + response.getStatusCode().value());
            }
            log.info("Transactional email sent via Brevo API (HTTP {}, subject='{}').",
                response.getStatusCode().value(), subject);
        } catch (HttpStatusCodeException e) {
            String safeBody = redactSecret(e.getResponseBodyAsString());
            log.error("Brevo email API failed with HTTP status {} for subject '{}': {}",
                e.getStatusCode().value(), subject, safeBody == null ? e.getStatusText() : safeBody);
            throw new IllegalStateException("Brevo email API failed with HTTP " + e.getStatusCode().value());
        } catch (RestClientException e) {
            log.error("Brevo email API request failed ({}) for subject '{}'.",
                e.getClass().getSimpleName(), subject);
            throw new IllegalStateException("Brevo email API connection failed: " + e.getClass().getSimpleName());
        }
    }

    private void sendViaSmtp(String toEmail, String subject, String textContent) {
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            throw new IllegalStateException("JavaMailSender is not configured for SMTP mode.");
        }
        SimpleMailMessage message = new SimpleMailMessage();
        if (fromEmail != null && !fromEmail.isBlank()) {
            message.setFrom(fromEmail.trim());
        }
        message.setTo(toEmail);
        message.setSubject(subject);
        message.setText(textContent);
        mailSender.send(message);
    }

    String buildFrontendUrl(String path) {
        String base = (frontendUrl == null || frontendUrl.isBlank())
            ? SecurityConfig.DEFAULT_PRODUCTION_FRONTEND_ORIGIN
            : frontendUrl.trim().replaceAll("/+$", "");
        return base + path;
    }

    private String fallbackName(String value, String fallback) {
        return (value == null || value.isBlank()) ? fallback : value.trim();
    }

    private String redactSecret(String text) {
        if (text == null || brevoApiKey == null || brevoApiKey.isBlank()) {
            return text;
        }
        return text.replace(brevoApiKey.trim(), "[REDACTED]");
    }

    private String escapeHtml(String value) {
        if (value == null) return "";
        return value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;");
    }
}
