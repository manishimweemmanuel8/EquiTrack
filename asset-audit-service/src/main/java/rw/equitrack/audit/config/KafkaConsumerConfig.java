package rw.equitrack.audit.config;

import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.support.serializer.JsonDeserializer;
import rw.equitrack.audit.consumer.DepreciationRunEventPayload;
import rw.equitrack.audit.consumer.LifecycleEventPayload;

import java.util.Map;

/**
 * The audit service consumes two distinct event payloads on two topics, so we
 * need a listener container factory per type — the global default-type on the
 * base consumer factory can only point at one payload class.
 */
@Configuration
public class KafkaConsumerConfig {

	private final KafkaProperties properties;

	public KafkaConsumerConfig(KafkaProperties properties) {
		this.properties = properties;
	}

	@Bean
	public ConcurrentKafkaListenerContainerFactory<String, LifecycleEventPayload>
			kafkaListenerContainerFactory() {
		ConcurrentKafkaListenerContainerFactory<String, LifecycleEventPayload> f =
				new ConcurrentKafkaListenerContainerFactory<>();
		f.setConsumerFactory(consumerFactory(LifecycleEventPayload.class));
		return f;
	}

	@Bean
	public ConcurrentKafkaListenerContainerFactory<String, DepreciationRunEventPayload>
			depreciationListenerContainerFactory() {
		ConcurrentKafkaListenerContainerFactory<String, DepreciationRunEventPayload> f =
				new ConcurrentKafkaListenerContainerFactory<>();
		f.setConsumerFactory(consumerFactory(DepreciationRunEventPayload.class));
		return f;
	}

	private <T> ConsumerFactory<String, T> consumerFactory(Class<T> defaultType) {
		Map<String, Object> props = properties.buildConsumerProperties();
		JsonDeserializer<T> value = new JsonDeserializer<>(defaultType);
		value.setUseTypeHeaders(false);
		value.addTrustedPackages("rw.equitrack.*");
		return new DefaultKafkaConsumerFactory<>(props, null, value);
	}
}
