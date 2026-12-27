package org.gamifiedplatform.mail;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MailServiceTest {

    @SuppressWarnings("unchecked")
    private MailService createMailService(JavaMailSender mailSender, String frontendUrl) {
        ObjectProvider<JavaMailSender> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(mailSender);
        MailService service = new MailService(provider, new RestTemplateBuilder(), 5000L);
        ReflectionTestUtils.setField(service, "mailProvider", "smtp");
        ReflectionTestUtils.setField(service, "frontendUrl", frontendUrl);
        ReflectionTestUtils.setField(service, "expiryHours", 24);
        ReflectionTestUtils.setField(service, "fromEmail", "noreply@eduquest.test");
        return service;
    }

    @Test
    void sendParentActivationLink_UsesNormalizedNewProductionDomain() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        MailService service = createMailService(mailSender, "  https://eduquest-kk.vercel.app///  ");

        service.sendParentActivationLink("parent@example.com", "Kavitha", "Diya", "tok-123");

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        String body = captor.getValue().getText();
        assertNotNull(body);
        assertTrue(body.contains("https://eduquest-kk.vercel.app/activate-parent?token=tok-123"));
    }

    @Test
    void sendParentChildLinkVerification_DefaultsToNewProductionDomainWhenBlank() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        MailService service = createMailService(mailSender, "   ");

        service.sendParentChildLinkVerification("parent@example.com", "Kavitha", "Arjun", "tok-456");

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        String body = captor.getValue().getText();
        assertNotNull(body);
        assertTrue(body.contains("https://eduquest-kk.vercel.app/activate-parent?mode=link&token=tok-456"));
    }

    @Test
    void buildFrontendUrl_UsesDefaultProductionDomain() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        MailService service = createMailService(mailSender, null);

        assertEquals(
                "https://eduquest-kk.vercel.app/activate-parent?token=abc",
                service.buildFrontendUrl("/activate-parent?token=abc")
        );
    }
}
