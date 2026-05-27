package rw.equitrack.shared.mail;

import java.util.Map;

public record MailMessage(
		String to,
		String subject,
		String template,
		Map<String, Object> variables) {

	public static MailMessage of(String to, String subject, String template, Map<String, Object> variables) {
		return new MailMessage(to, subject, template, variables == null ? Map.of() : variables);
	}
}
