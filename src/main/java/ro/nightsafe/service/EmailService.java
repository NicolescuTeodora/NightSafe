package ro.nightsafe.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;

/**
 * Sends application e-mails asynchronously.
 * When no SMTP server is configured, the message is written to the log instead.
 */
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final ObjectProvider<JavaMailSender> mailSender;
    private final String sender;

    public EmailService(ObjectProvider<JavaMailSender> mailSender,
                        @Value("${nightsafe.mail.from}") String sender) {
        this.mailSender = mailSender;
        this.sender = sender;
    }

    @Async
    public void send(Collection<String> recipients, String subject, String text) {
        List<String> to = recipients.stream()
                .filter(address -> address != null && !address.isBlank())
                .map(String::trim)
                .distinct()
                .toList();
        if (to.isEmpty()) {
            return;
        }

        JavaMailSender smtp = mailSender.getIfAvailable();
        if (smtp == null) {
            log.info("\n===== E-MAIL (SMTP not configured, not sent) =====\nTo: {}\nSubject: {}\n\n{}\n"
                    + "==================================================", to, subject, text);
            return;
        }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(sender);
            message.setTo(to.toArray(String[]::new));
            message.setSubject(subject);
            message.setText(text);
            smtp.send(message);
            log.info("E-mail sent to {}: {}", to, subject);
        } catch (Exception e) {
            log.warn("Could not send e-mail to {}: {}", to, e.getMessage());
        }
    }
}
