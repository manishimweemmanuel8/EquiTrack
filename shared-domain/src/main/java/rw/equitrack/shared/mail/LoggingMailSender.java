package rw.equitrack.shared.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class LoggingMailSender implements MailSender {

	private static final Logger log = LoggerFactory.getLogger(LoggingMailSender.class);

	@Override
	public void send(MailMessage message) {
		log.info("MAIL to={} subject=\"{}\" template={} vars={}",
				message.to(), message.subject(), message.template(), message.variables());
	}
}
