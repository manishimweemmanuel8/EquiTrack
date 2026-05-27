package rw.equitrack.assetcore.service;

import rw.equitrack.assetcore.domain.AssetLifecycle;

public class IllegalLifecycleTransitionException extends RuntimeException {

	private final AssetLifecycle from;
	private final AssetLifecycle to;

	public IllegalLifecycleTransitionException(AssetLifecycle from, AssetLifecycle to) {
		super("illegal lifecycle transition: " + from + " -> " + to);
		this.from = from;
		this.to = to;
	}

	public AssetLifecycle getFrom() { return from; }
	public AssetLifecycle getTo() { return to; }
}
