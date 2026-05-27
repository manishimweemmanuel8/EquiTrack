package rw.equitrack.audit.export;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import rw.equitrack.audit.domain.AuditEvent;
import rw.equitrack.audit.domain.DepreciationLineDoc;
import rw.equitrack.audit.repo.AuditEventRepository;
import rw.equitrack.audit.repo.DepreciationLineRepository;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class ComplianceExportService {

	private final DepreciationLineRepository lineRepo;
	private final AuditEventRepository auditRepo;

	public ComplianceExportService(DepreciationLineRepository lineRepo, AuditEventRepository auditRepo) {
		this.lineRepo = lineRepo;
		this.auditRepo = auditRepo;
	}

	public ExportData gather(UUID tenantId, LocalDate periodStart) {
		List<DepreciationLineDoc> lines = lineRepo
				.findByTenantIdAndPeriodOrderByOrgNodeIdAscAssetIdAsc(tenantId, periodStart);
		Map<UUID, AuditEvent> latestByAsset = new HashMap<>();
		for (DepreciationLineDoc d : lines) {
			if (latestByAsset.containsKey(d.getAssetId())) continue;
			List<AuditEvent> events = auditRepo
					.findByTenantIdAndAssetIdOrderByOccurredAtDesc(tenantId, d.getAssetId(),
							PageRequest.of(0, 1)).getContent();
			if (!events.isEmpty()) latestByAsset.put(d.getAssetId(), events.get(0));
		}
		return new ExportData(lines, latestByAsset);
	}

	public record ExportData(List<DepreciationLineDoc> lines, Map<UUID, AuditEvent> latestEventByAsset) {}
}
