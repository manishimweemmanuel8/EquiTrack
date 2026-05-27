package rw.equitrack.audit.domain;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Document(collection = "depreciation_lines")
@CompoundIndex(name = "tenant_period_asset_idx",
		def = "{'tenantId': 1, 'period': -1, 'assetId': 1}")
@CompoundIndex(name = "tenant_run_asset_uq",
		def = "{'tenantId': 1, 'runId': 1, 'assetId': 1}", unique = true)
public class DepreciationLineDoc {

	@Id
	private String id;

	private UUID tenantId;
	private UUID runId;
	private UUID orgNodeId;
	private UUID assetId;
	private LocalDate period;
	private String method;
	private String status;
	private BigDecimal cost;
	private BigDecimal salvageValue;
	private BigDecimal periodDepreciation;
	private BigDecimal accumulatedDepreciation;
	private BigDecimal netBookValue;
	private String checksum;
	private OffsetDateTime receivedAt;

	public DepreciationLineDoc() {}

	public String getId() { return id; }
	public void setId(String id) { this.id = id; }
	public UUID getTenantId() { return tenantId; }
	public void setTenantId(UUID tenantId) { this.tenantId = tenantId; }
	public UUID getRunId() { return runId; }
	public void setRunId(UUID runId) { this.runId = runId; }
	public UUID getOrgNodeId() { return orgNodeId; }
	public void setOrgNodeId(UUID orgNodeId) { this.orgNodeId = orgNodeId; }
	public UUID getAssetId() { return assetId; }
	public void setAssetId(UUID assetId) { this.assetId = assetId; }
	public LocalDate getPeriod() { return period; }
	public void setPeriod(LocalDate period) { this.period = period; }
	public String getMethod() { return method; }
	public void setMethod(String method) { this.method = method; }
	public String getStatus() { return status; }
	public void setStatus(String status) { this.status = status; }
	public BigDecimal getCost() { return cost; }
	public void setCost(BigDecimal cost) { this.cost = cost; }
	public BigDecimal getSalvageValue() { return salvageValue; }
	public void setSalvageValue(BigDecimal salvageValue) { this.salvageValue = salvageValue; }
	public BigDecimal getPeriodDepreciation() { return periodDepreciation; }
	public void setPeriodDepreciation(BigDecimal v) { this.periodDepreciation = v; }
	public BigDecimal getAccumulatedDepreciation() { return accumulatedDepreciation; }
	public void setAccumulatedDepreciation(BigDecimal v) { this.accumulatedDepreciation = v; }
	public BigDecimal getNetBookValue() { return netBookValue; }
	public void setNetBookValue(BigDecimal v) { this.netBookValue = v; }
	public String getChecksum() { return checksum; }
	public void setChecksum(String checksum) { this.checksum = checksum; }
	public OffsetDateTime getReceivedAt() { return receivedAt; }
	public void setReceivedAt(OffsetDateTime t) { this.receivedAt = t; }
}
