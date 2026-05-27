package rw.equitrack.assetcore.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.equitrack.assetcore.domain.Asset;
import rw.equitrack.assetcore.domain.AssetLifecycle;
import rw.equitrack.assetcore.domain.LifecycleStateMachine;
import rw.equitrack.assetcore.events.AssetLifecycleEvent;
import rw.equitrack.assetcore.events.AssetLifecyclePublisher;
import rw.equitrack.assetcore.repo.AssetRepository;
import rw.equitrack.shared.tenant.TenantContext;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

@Service
public class AssetLifecycleService {

	private static final Map<AssetLifecycle, String> EVENT_TYPE = Map.of(
			AssetLifecycle.REGISTERED,  "REGISTERED",
			AssetLifecycle.IN_SERVICE,  "COMMISSIONED",
			AssetLifecycle.DISPOSED,    "DISPOSED",
			AssetLifecycle.WRITTEN_OFF, "WRITTEN_OFF"
	);

	private final AssetRepository assets;
	private final AssetLifecyclePublisher publisher;

	public AssetLifecycleService(AssetRepository assets, AssetLifecyclePublisher publisher) {
		this.assets = assets;
		this.publisher = publisher;
	}

	@Transactional
	public Asset transition(UUID assetId, AssetLifecycle target, String reason, UUID actorId) {
		Asset asset = assets.findById(assetId).orElseThrow(() -> new AssetNotFoundException(assetId));
		AssetLifecycle from = asset.getLifecycleStatus();
		if (!LifecycleStateMachine.canTransition(from, target)) {
			throw new IllegalLifecycleTransitionException(from, target);
		}
		asset.setLifecycleStatus(target);
		Asset saved = assets.save(asset);
		publishTransition(saved, from, target, reason, actorId);
		return saved;
	}

	public void publishTransition(Asset asset, AssetLifecycle from, AssetLifecycle to, String reason, UUID actorId) {
		AssetLifecycleEvent event = new AssetLifecycleEvent(
				UUID.randomUUID().toString(),
				OffsetDateTime.now(),
				TenantContext.get(),
				asset.getId(),
				EVENT_TYPE.getOrDefault(to, to.name()),
				from == null ? null : from.name(),
				to.name(),
				null,
				reason,
				actorId);
		publisher.publish(event);
	}
}
