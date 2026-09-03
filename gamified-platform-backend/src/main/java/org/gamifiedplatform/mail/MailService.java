package org.gamifiedplatform.mail;

import lombok.RequiredArgsConstructor;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class MailService {

    private final JavaMailSender mailSender;

    public void sendParentCredentials(String toEmail, String parentName, String tempPassword) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(toEmail);
        message.setSubject("Your Parent Account - Gamified Learning Platform");
        message.setText(
            "Dear " + parentName + ",\n\n" +
            "Your parent account has been created on the Gamified Learning Platform.\n\n" +
            "Login Credentials:\n" +
            "Username (Email): " + toEmail + "\n" +
            "Temporary Password: " + tempPassword + "\n\n" +
            "Login at: http://localhost:3000/login\n\n" +
            "Please change your password after first login.\n\n" +
            "Regards,\nGamified Learning Platform Team"
        );
        mailSender.send(message);
    }
}
