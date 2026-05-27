package rw.equitrack.assetcore.service;

public class TemplateNotFoundException extends RuntimeException {
	public TemplateNotFoundException(String code) {
		super("No published template with code: " + code);
	}
}
