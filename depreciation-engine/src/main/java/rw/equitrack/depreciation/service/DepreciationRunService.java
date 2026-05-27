package rw.equitrack.depreciation.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.equitrack.depreciation.domain.DepreciationLine;
import rw.equitrack.depreciation.domain.DepreciationMethod;
import rw.equitrack.depreciation.domain.DepreciationRun;
import rw.equitrack.depreciation.domain.LineStatus;
import rw.equitrack.depreciation.domain.RunStatus;
import rw.equitrack.depreciation.events.DepreciationRunPublisher;
import rw.equitrack.depreciation.repo.DepreciationLineRepository;
import rw.equitrack.depreciation.repo.DepreciationRunRepository;
import rw.equitrack.shared.tenant.TenantContext;

import jakarta.annotation.PostConstruct;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class DepreciationRunService {

	private final SnapshotBuilder snapshotBuilder;
	private final List<DepreciationCalculator> calculatorList;
	private final ChecksumService checksumService;
	private final DepreciationRunRepository runRepo;
	private final DepreciationLineRepository lineRepo;
	private final DepreciationRunPublisher publisher;
	private final Map<DepreciationMethod, DepreciationCalculator> calculators = new EnumMap<>(DepreciationMethod.class);

	public DepreciationRunService(SnapshotBuilder snapshotBuilder,
	                              List<DepreciationCalculator> calculators,
	                              ChecksumService checksumService,
	                              DepreciationRunRepository runRepo,
	                              DepreciationLineRepository lineRepo,
	                              DepreciationRunPublisher publisher) {
		this.snapshotBuilder = snapshotBuilder;
		this.calculatorList = calculators;
		this.checksumService = checksumService;
		this.runRepo = runRepo;
		this.lineRepo = lineRepo;
		this.publisher = publisher;
	}

	@PostConstruct
	void indexCalculators() {
		for (DepreciationCalculator c : calculatorList) calculators.put(c.method(), c);
	}

	@Transactional
	public DepreciationRun trigger(UUID orgNodeId, YearMonth period,
	                               Map<UUID, BigDecimal> unitsProducedByAsset,
	                               UUID triggeredBy) {
		UUID tenantId = TenantContext.get();
		LocalDate periodStart = period.atDay(1);

		var existing = runRepo.findFirstByTenantIdAndOrgNodeIdAndPeriod(tenantId, orgNodeId, periodStart);
		if (existing.isPresent()) {
			return existing.get();
		}
		LocalDate asOf = period.atEndOfMonth();
		Map<UUID, BigDecimal> units = unitsProducedByAsset == null ? Map.of() : unitsProducedByAsset;

		DepreciationRun run = new DepreciationRun();
		run.setTenantId(tenantId);
		run.setOrgNodeId(orgNodeId);
		run.setPeriod(periodStart);
		run.setMethod(DepreciationMethod.STRAIGHT_LINE);
		run.setStatus(RunStatus.PENDING);
		run.setTriggeredBy(triggeredBy);

		try {
			SnapshotBuilder.Snapshot snapshot = snapshotBuilder.build(orgNodeId, periodStart);
			JsonNode snapshotJson = snapshotBuilder.toJson(snapshot);
			run.setInputsSnapshot(snapshotJson);
			run = runRepo.save(run);

			DepreciationMethod headerMethod = snapshot.inputs().stream()
					.map(SnapshotBuilder.AssetInput::method)
					.filter(m -> m != null)
					.findFirst()
					.orElse(DepreciationMethod.STRAIGHT_LINE);
			run.setMethod(headerMethod);

			List<DepreciationLine> lines = new ArrayList<>();
			for (SnapshotBuilder.AssetInput in : snapshot.inputs()) {
				DepreciationLine line = new DepreciationLine();
				line.setTenantId(tenantId);
				line.setRunId(run.getId());
				line.setAssetId(in.assetId());
				line.setMethod(in.method());
				if (in.missing() != null) {
					line.setStatus(LineStatus.SKIPPED_MISSING_INPUT);
					line.setSkipReason("missing: " + in.missing());
				} else {
					DepreciationCalculator calc = calculators.get(in.method());
					if (calc == null) {
						line.setStatus(LineStatus.SKIPPED_MISSING_INPUT);
						line.setSkipReason("no calculator for method " + in.method());
					} else {
						CalculationInputs inputs = new CalculationInputs(
								in.cost(), in.salvageValue(), in.usefulLifeMonths(),
								in.inServiceDate(), asOf,
								in.decliningRate(),
								units.get(in.assetId()),
								in.totalExpectedUnits(),
								null);
						LineResult r = calc.calculate(inputs);
						line.setStatus(r.status());
						line.setSkipReason(r.skipReason());
						line.setCost(r.cost());
						line.setSalvageValue(r.salvageValue());
						line.setUsefulLifeMonths(r.usefulLifeMonths());
						line.setInServiceDate(r.inServiceDate());
						line.setMonthsElapsed(r.monthsElapsed());
						line.setMonthlyDepreciation(r.monthlyDepreciation());
						line.setPeriodDepreciation(r.periodDepreciation());
						line.setAccumulatedDepreciation(r.accumulatedDepreciation());
						line.setNetBookValue(r.netBookValue());
						line.setUnitsProduced(r.unitsProduced());
						line.setTotalExpectedUnits(r.totalExpectedUnits());
						line.setDecliningRate(r.decliningRate());
					}
				}
				lines.add(line);
			}
			lineRepo.saveAll(lines);

			String checksum = checksumService.compute(snapshotJson, lines);
			run.setChecksum(checksum);
			run.setLineCount(lines.size());
			run.setStatus(RunStatus.COMPLETED);
			run.setCompletedAt(OffsetDateTime.now());
			DepreciationRun saved = runRepo.save(run);
			publisher.publish(saved, lines);
			return saved;
		} catch (RuntimeException ex) {
			run.setStatus(RunStatus.FAILED);
			run.setError(ex.getMessage());
			run.setCompletedAt(OffsetDateTime.now());
			if (run.getId() == null) runRepo.save(run);
			return runRepo.save(run);
		}
	}
}
