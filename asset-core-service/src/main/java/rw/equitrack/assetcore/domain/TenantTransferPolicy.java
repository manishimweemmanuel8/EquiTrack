package rw.equitrack.assetcore.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "tenant_transfer_policy", schema = "asset_core")
@EntityListeners(AuditingEntityListener.class)
public class TenantTransferPolicy {

	@Id
	@Column(name = "tenant_id", nullable = false, updatable = false)
	private UUID tenantId;

	@Column(name = "transfer_threshold_amount")
	private BigDecimal thresholdAmount;

	@Column(name = "transfer_threshold_currency", length = 3)
	private String thresholdCurrency;

	@Column(name = "transfer_ttl_days", nullable = false)
	private Integer ttlDays;

	@CreatedDate
	@Column(name = "created_at", nullable = false, updatable = false)
	private OffsetDateTime createdAt;

	@LastModifiedDate
	@Column(name = "updated_at", nullable = false)
	private OffsetDateTime updatedAt;

	@Version
	@Column(name = "lock_version", nullable = false)
	private Long version;
}
