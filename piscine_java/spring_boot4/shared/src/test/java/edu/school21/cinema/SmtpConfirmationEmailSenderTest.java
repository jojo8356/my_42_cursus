package edu.school21.cinema;

import edu.school21.cinema.services.SmtpConfirmationEmailSender;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.MessageSource;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;

class SmtpConfirmationEmailSenderTest {
    @Test
    void sendsTheExpectedSingleUseConfirmationUrlUsingLocalizedMessageText() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        MessageSource messages = mock(MessageSource.class);
        when(messages.getMessage(eq("mail.confirm.subject"), org.mockito.ArgumentMatchers.<Object[]>isNull(),
                eq(Locale.FRENCH))).thenReturn("Confirmez votre compte");
        when(messages.getMessage(eq("mail.confirm.body"), any(Object[].class), eq(Locale.FRENCH)))
                .thenAnswer(invocation -> "Ouvrez " + ((Object[]) invocation.getArgument(1))[0]);
        SmtpConfirmationEmailSender sender = new SmtpConfirmationEmailSender(
                mailSender, messages, "noreply@example.test", "https://cinema.example.test///");

        sender.send("ada@example.test", "eaa0f7c2-66aa-424e-9a5f-3c91e7d60633", Locale.FRENCH);

        ArgumentCaptor<SimpleMailMessage> captured = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captured.capture());
        SimpleMailMessage sent = captured.getValue();
        assertEquals("noreply@example.test", sent.getFrom());
        assertEquals("ada@example.test", sent.getTo()[0]);
        assertEquals("Confirmez votre compte", sent.getSubject());
        assertTrue(sent.getText().contains(
                "https://cinema.example.test/confirm/eaa0f7c2-66aa-424e-9a5f-3c91e7d60633"));
    }
}
