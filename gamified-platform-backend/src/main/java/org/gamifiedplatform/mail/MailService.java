package org.gamifiedplatform.mail;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class MailService {

    private final JavaMailSender mailSender;

    @Value("${app.frontend-url:http://localhost:3000}")
    private String frontendUrl;

    public void sendParentActivationLink(String toEmail, String parentName, String studentName, String rawToken) {
        String activationUrl = frontendUrl + "/activate-parent?token=" + rawToken;
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(toEmail);
        message.setSubject("Activate Your Parent Account - EduQuest");
        message.setText(
            "Dear " + parentName + ",\n\n" +
            "Your child (" + studentName + ") registered on EduQuest – Gamified Learning Platform.\n\n" +
            "Please activate your parent account and set your own secure password using this one-time link (expires in 24 hours):\n" +
            activationUrl + "\n\n" +
            "If you did not expect this email, you may safely ignore it.\n\n" +
            "Regards,\nEduQuest Team"
        );
        mailSender.send(message);
    }

    public void sendParentChildLinkVerification(String toEmail, String parentName, String studentName, String rawToken) {
        String verifyUrl = frontendUrl + "/activate-parent?mode=link&token=" + rawToken;
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(toEmail);
        message.setSubject("Verify Additional Child Link - EduQuest");
        message.setText(
            "Dear " + parentName + ",\n\n" +
            "A new student account (" + studentName + ") requested to link to your existing EduQuest parent account.\n\n" +
            "To approve and link this child to your parent dashboard, click this one-time verification link (expires in 24 hours):\n" +
            verifyUrl + "\n\n" +
            "If you did not authorize this request, do not click the link.\n\n" +
            "Regards,\nEduQuest Team"
        );
        mailSender.send(message);
    }
}
