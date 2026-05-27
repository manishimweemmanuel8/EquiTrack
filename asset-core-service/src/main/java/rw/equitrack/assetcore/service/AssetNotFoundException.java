package rw.equitrack.assetcore.service;

import java.util.UUID;

public class AssetNotFoundException extends RuntimeException {
	public AssetNotFoundException(UUID id) {
		super("asset not found: " + id);
	}
}
