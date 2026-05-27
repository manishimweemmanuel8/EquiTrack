package rw.equitrack.assetcore.service;

import java.util.UUID;

public class OrgNodeNotFoundException extends RuntimeException {
	public OrgNodeNotFoundException(UUID id) {
		super("org_node not found or belongs to another tenant: " + id);
	}
}
