package rw.equitrack.depreciation.domain;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rw.equitrack.shared.domain.TenantAwareEntity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "depreciation_line", schema = "depreciation")
@AttributeOverride(name = "version", column = @Column(name = "lock_version", nullable = false))
public class DepreciationLine extends TenantAwareEntity {

	@Column(name = "run_id", nullable = false)
	private UUID runId;

	@Column(name = "asset_id", nullable = false)
	private UUID assetId;

	@Column private BigDecimal cost;
	@Column(name = "salvage_value") private BigDecimal salvageValue;
	@Column(name = "useful_life_months") private Integer usefulLifeMonths;
	@Column(name = "in_service_date") private LocalDate inServiceDate;
	@Column(name = "months_elapsed") private Integer monthsElapsed;
	@Column(name = "monthly_depreciation") private BigDecimal monthlyDepreciation;
	@Column(name = "period_depreciation") private BigDecimal periodDepreciation;
	@Column(name = "accumulated_depreciation") private BigDecimal accumulatedDepreciation;
	@Column(name = "net_book_value") private BigDecimal netBookValue;

	@Enumerated(EnumType.STRING)
	@Column(length = 32)
	private DepreciationMethod method;

	@Column(name = "units_produced") private BigDecimal unitsProduced;
	@Column(name = "total_expected_units") private BigDecimal totalExpectedUnits;
	@Column(name = "declining_rate") private BigDecimal decliningRate;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 32)
	private LineStatus status;

	@Column(name = "skip_reason")
	private String skipReason;
}
