package rw.equitrack.assetcore.service;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import rw.equitrack.assetcore.domain.Asset;
import rw.equitrack.assetcore.domain.AssetLifecycle;
import rw.equitrack.assetcore.events.AssetLifecycleEvent;
import rw.equitrack.assetcore.events.AssetLifecyclePublisher;
import rw.equitrack.assetcore.repo.AssetRepository;
import rw.equitrack.shared.tenant.TenantContext;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AssetLifecycleServiceTest {

	private final AssetRepository repo = mock(AssetRepository.class);
	private final AssetLifecyclePublisher publisher = mock(AssetLifecyclePublisher.class);
	private final AssetLifecycleService svc = new AssetLifecycleService(repo, publisher);

	private Asset asset(AssetLifecycle status) {
		Asset a = new Asset();
		a.setId(UUID.randomUUID());
		a.setTenantId(UUID.randomUUID());
		a.setLifecycleStatus(status);
		return a;
	}

	@Test
	void transitionPersistsAndPublishesEvent() {
		Asset a = asset(AssetLifecycle.REGISTERED);
		when(repo.findById(a.getId())).thenReturn(Optional.of(a));
		when(repo.save(any(Asset.class))).thenAnswer(inv -> inv.getArgument(0));
		TenantContext.set(a.getTenantId());
		try {
			Asset result = svc.transition(a.getId(), AssetLifecycle.IN_SERVICE, "in use", null);
			assertThat(result.getLifecycleStatus()).isEqualTo(AssetLifecycle.IN_SERVICE);
			ArgumentCaptor<AssetLifecycleEvent> ev = ArgumentCaptor.forClass(AssetLifecycleEvent.class);
			verify(publisher).publish(ev.capture());
			assertThat(ev.getValue().type()).isEqualTo("COMMISSIONED");
			assertThat(ev.getValue().fromStatus()).isEqualTo("REGISTERED");
			assertThat(ev.getValue().toStatus()).isEqualTo("IN_SERVICE");
			assertThat(ev.getValue().assetId()).isEqualTo(a.getId());
		} finally {
			TenantContext.clear();
		}
	}

	@Test
	void illegalTransitionThrowsAndDoesNotPublish() {
		Asset a = asset(AssetLifecycle.DISPOSED);
		when(repo.findById(a.getId())).thenReturn(Optional.of(a));
		assertThatThrownBy(() -> svc.transition(a.getId(), AssetLifecycle.IN_SERVICE, null, null))
				.isInstanceOf(IllegalLifecycleTransitionException.class);
		verifyNoInteractions(publisher);
	}

	@Test
	void missingAssetThrows() {
		UUID id = UUID.randomUUID();
		when(repo.findById(id)).thenReturn(Optional.empty());
		assertThatThrownBy(() -> svc.transition(id, AssetLifecycle.IN_SERVICE, null, null))
				.isInstanceOf(AssetNotFoundException.class);
	}
}
