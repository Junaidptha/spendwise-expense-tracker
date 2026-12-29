package com.spendwise.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

class EmailServiceTest {

    private final JavaMailSender mailSender = mock(JavaMailSender.class);

    @Test
    void send_buildsAndSendsTheMessage() {
        EmailService service = new EmailService(mailSender, "noreply@spendwise.test");

        boolean sent = service.send("asha@test.com", "Hello", "Body text");

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        SimpleMailMessage message = captor.getValue();
        assertThat(sent).isTrue();
        assertThat(message.getFrom()).isEqualTo("noreply@spendwise.test");
        assertThat(message.getTo()).containsExactly("asha@test.com");
        assertThat(message.getSubject()).isEqualTo("Hello");
        assertThat(message.getText()).isEqualTo("Body text");
    }

    @Test
    void send_whenEmailIsNotConfigured_skipsSilently() {
        EmailService service = new EmailService(mailSender, "");

        assertThat(service.send("asha@test.com", "Hello", "Body")).isFalse();
        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void send_whenMailServerFails_exceptionReachesTheCaller() {
        EmailService service = new EmailService(mailSender, "noreply@spendwise.test");
        doThrow(new MailSendException("SMTP down")).when(mailSender).send(any(SimpleMailMessage.class));

        assertThrows(MailSendException.class, () -> service.send("asha@test.com", "Hello", "Body"));
    }
}
