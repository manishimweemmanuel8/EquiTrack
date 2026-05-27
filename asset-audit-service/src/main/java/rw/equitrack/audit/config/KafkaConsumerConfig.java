package rw.equitrack.audit.config;

import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.serializer.JsonDeserializer;
import org.springframework.kafka.support.serializer.JsonSerializer;
import org.springframework.util.backoff.FixedBackOff;
import rw.equitrack.audit.consumer.DepreciationRunEventPayload;
import rw.equitrack.audit.consumer.LifecycleEventPayload;

import java.util.HashMap;
import java.util.Map;

/**
 * The audit service consumes two distinct event payloads on two topics, so we
 * need a listener container factory per type — the global default-type on the
 * base consumer factory can only point at one payload class.
 */
@Configuration
@EnableConfigurationProperties(KafkaProperties.class)
public class KafkaConsumerConfig {

	private final KafkaProperties properties;

	public KafkaConsumerConfig(KafkaProperties properties) {
		this.properties = properties;
	}

	@Bean
	public ProducerFactory<String, Object> dltProducerFactory() {
		Map<String, Object> props = new HashMap<>(properties.buildProducerProperties());
		props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
		props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JsonSerializer.class);
		return new DefaultKafkaProducerFactory<>(props);
	}

	@Bean
	public KafkaTemplate<String, Object> dltKafkaTemplate(ProducerFactory<String, Object> dltProducerFactory) {
		return new KafkaTemplate<>(dltProducerFactory);
	}

	/**
	 * 3 retries with 2s back-off, then route to <topic>.DLT. The recoverer
	 * preserves the original partition so consumer-lag math on the DLT mirrors
	 * the source topic.
	 */
	@Bean
	public DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, Object> dltKafkaTemplate) {
		DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(
				dltKafkaTemplate,
				(record, ex) -> new TopicPartition(record.topic() + ".DLT", record.partition()));
		return new DefaultErrorHandler(recoverer, new FixedBackOff(2000L, 3));
	}

	@Bean
	public ConcurrentKafkaListenerContainerFactory<String, LifecycleEventPayload>
			kafkaListenerContainerFactory(DefaultErrorHandler kafkaErrorHandler) {
		ConcurrentKafkaListenerContainerFactory<String, LifecycleEventPayload> f =
				new ConcurrentKafkaListenerContainerFactory<>();
		f.setConsumerFactory(consumerFactory(LifecycleEventPayload.class));
		f.setCommonErrorHandler(kafkaErrorHandler);
		return f;
	}

	@Bean
	public ConcurrentKafkaListenerContainerFactory<String, DepreciationRunEventPayload>
			depreciationListenerContainerFactory(DefaultErrorHandler kafkaErrorHandler) {
		ConcurrentKafkaListenerContainerFactory<String, DepreciationRunEventPayload> f =
				new ConcurrentKafkaListenerContainerFactory<>();
		f.setConsumerFactory(consumerFactory(DepreciationRunEventPayload.class));
		f.setCommonErrorHandler(kafkaErrorHandler);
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
