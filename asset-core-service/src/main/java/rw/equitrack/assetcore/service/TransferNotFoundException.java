package rw.equitrack.assetcore.service;

import java.util.UUID;

public class TransferNotFoundException extends RuntimeException {
	public TransferNotFoundException(UUID id) {
		super("Custody transfer not found: " + id);
	}
}
