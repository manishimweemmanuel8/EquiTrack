package rw.equitrack.assetcore.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LifecycleStateMachineTest {

	@Test
	void allowedTransitions() {
		assertThat(LifecycleStateMachine.canTransition(AssetLifecycle.DRAFT, AssetLifecycle.REGISTERED)).isTrue();
		assertThat(LifecycleStateMachine.canTransition(AssetLifecycle.REGISTERED, AssetLifecycle.IN_SERVICE)).isTrue();
		assertThat(LifecycleStateMachine.canTransition(AssetLifecycle.REGISTERED, AssetLifecycle.DISPOSED)).isTrue();
		assertThat(LifecycleStateMachine.canTransition(AssetLifecycle.REGISTERED, AssetLifecycle.WRITTEN_OFF)).isTrue();
		assertThat(LifecycleStateMachine.canTransition(AssetLifecycle.IN_SERVICE, AssetLifecycle.DISPOSED)).isTrue();
		assertThat(LifecycleStateMachine.canTransition(AssetLifecycle.IN_SERVICE, AssetLifecycle.WRITTEN_OFF)).isTrue();
	}

	@Test
	void illegalTransitionsRejected() {
		assertThat(LifecycleStateMachine.canTransition(AssetLifecycle.DRAFT, AssetLifecycle.IN_SERVICE)).isFalse();
		assertThat(LifecycleStateMachine.canTransition(AssetLifecycle.DRAFT, AssetLifecycle.DISPOSED)).isFalse();
		assertThat(LifecycleStateMachine.canTransition(AssetLifecycle.REGISTERED, AssetLifecycle.DRAFT)).isFalse();
		assertThat(LifecycleStateMachine.canTransition(AssetLifecycle.IN_SERVICE, AssetLifecycle.REGISTERED)).isFalse();
		assertThat(LifecycleStateMachine.canTransition(AssetLifecycle.DISPOSED, AssetLifecycle.IN_SERVICE)).isFalse();
		assertThat(LifecycleStateMachine.canTransition(AssetLifecycle.WRITTEN_OFF, AssetLifecycle.IN_SERVICE)).isFalse();
		assertThat(LifecycleStateMachine.canTransition(AssetLifecycle.DISPOSED, AssetLifecycle.WRITTEN_OFF)).isFalse();
	}
}
