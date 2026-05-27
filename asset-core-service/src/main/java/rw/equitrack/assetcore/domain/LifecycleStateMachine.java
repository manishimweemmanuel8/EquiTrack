package rw.equitrack.assetcore.domain;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Allowed transitions for the asset lifecycle. Custody transfers do NOT change
 * lifecycle status and are not represented here — they are emitted as a separate
 * event type from CustodyService.
 */
public final class LifecycleStateMachine {

	private static final Map<AssetLifecycle, Set<AssetLifecycle>> ALLOWED = Map.of(
			AssetLifecycle.DRAFT,       EnumSet.of(AssetLifecycle.REGISTERED),
			AssetLifecycle.REGISTERED,  EnumSet.of(AssetLifecycle.IN_SERVICE, AssetLifecycle.DISPOSED, AssetLifecycle.WRITTEN_OFF),
			AssetLifecycle.IN_SERVICE,  EnumSet.of(AssetLifecycle.DISPOSED, AssetLifecycle.WRITTEN_OFF),
			AssetLifecycle.DISPOSED,    EnumSet.noneOf(AssetLifecycle.class),
			AssetLifecycle.WRITTEN_OFF, EnumSet.noneOf(AssetLifecycle.class)
	);

	private LifecycleStateMachine() {}

	public static boolean canTransition(AssetLifecycle from, AssetLifecycle to) {
		return ALLOWED.getOrDefault(from, Set.of()).contains(to);
	}

	public static Set<AssetLifecycle> nextStates(AssetLifecycle from) {
		return ALLOWED.getOrDefault(from, Set.of());
	}
}
