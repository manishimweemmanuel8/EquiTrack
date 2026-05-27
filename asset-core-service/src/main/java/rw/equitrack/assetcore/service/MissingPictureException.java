package rw.equitrack.assetcore.service;

public class MissingPictureException extends RuntimeException {
	public MissingPictureException() {
		super("at least one picture is required");
	}
}
