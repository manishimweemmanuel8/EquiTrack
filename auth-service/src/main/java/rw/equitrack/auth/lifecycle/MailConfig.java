package rw.equitrack.auth.lifecycle;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import rw.equitrack.shared.mail.LoggingMailSender;
import rw.equitrack.shared.mail.MailSender;

@Configuration
public class MailConfig {

	@Bean
	@ConditionalOnMissingBean
	MailSender mailSender() {
		return new LoggingMailSender();
	}
}
