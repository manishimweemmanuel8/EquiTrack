package rw.equitrack.assetcore.service;

import rw.equitrack.assetcore.domain.AssetLifecycle;

public class CustodyNotTransferableException extends RuntimeException {
	public CustodyNotTransferableException(AssetLifecycle status) {
		super("custody cannot be transferred for asset in status " + status);
	}
}
