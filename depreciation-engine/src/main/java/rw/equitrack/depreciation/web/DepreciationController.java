package rw.equitrack.depreciation.web;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import rw.equitrack.depreciation.domain.DepreciationLine;
import rw.equitrack.depreciation.domain.DepreciationRun;
import rw.equitrack.depreciation.repo.DepreciationLineRepository;
import rw.equitrack.depreciation.repo.DepreciationRunRepository;
import rw.equitrack.depreciation.service.DepreciationRunService;
import rw.equitrack.depreciation.web.DepreciationDtos.LineResponse;
import rw.equitrack.depreciation.web.DepreciationDtos.RunResponse;
import rw.equitrack.depreciation.web.DepreciationDtos.TriggerRunRequest;
import rw.equitrack.shared.tenant.TenantContext;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/runs")
public class DepreciationController {

	private final DepreciationRunService runService;
	private final DepreciationRunRepository runRepo;
	private final DepreciationLineRepository lineRepo;

	public DepreciationController(DepreciationRunService runService,
	                              DepreciationRunRepository runRepo,
	                              DepreciationLineRepository lineRepo) {
		this.runService = runService;
		this.runRepo = runRepo;
		this.lineRepo = lineRepo;
	}

	@PostMapping
	public RunResponse trigger(@Valid @RequestBody TriggerRunRequest req) {
		DepreciationRun run = runService.trigger(req.orgNodeId(), req.period(), req.unitsProducedByAsset(), null);
		return toRun(run);
	}

	@GetMapping
	public List<RunResponse> list(@RequestParam(defaultValue = "0") int page,
	                              @RequestParam(defaultValue = "20") int size) {
		UUID tenantId = TenantContext.get();
		Page<DepreciationRun> p = runRepo.findByTenantIdOrderByCreatedAtDesc(
				tenantId, PageRequest.of(page, size));
		return p.getContent().stream().map(this::toRun).toList();
	}

	@GetMapping("/{id}")
	public ResponseEntity<RunResponse> get(@PathVariable UUID id) {
		return runRepo.findById(id).map(r -> ResponseEntity.ok(toRun(r)))
				.orElseGet(() -> ResponseEntity.notFound().build());
	}

	@GetMapping("/{id}/lines")
	public List<LineResponse> lines(@PathVariable UUID id,
	                                @RequestParam(required = false) UUID assetId,
	                                @RequestParam(defaultValue = "0") int page,
	                                @RequestParam(defaultValue = "100") int size) {
		PageRequest pr = PageRequest.of(page, size, Sort.by("assetId"));
		Page<DepreciationLine> p = assetId != null
				? lineRepo.findByRunIdAndAssetIdOrderByAssetId(id, assetId, pr)
				: lineRepo.findByRunIdOrderByAssetId(id, pr);
		return p.getContent().stream().map(this::toLine).toList();
	}

	private RunResponse toRun(DepreciationRun r) {
		return new RunResponse(r.getId(), r.getOrgNodeId(), r.getPeriod(),
				r.getMethod().name(), r.getStatus().name(), r.getChecksum(),
				r.getLineCount(), r.getError(), r.getCreatedAt(), r.getCompletedAt());
	}

	private LineResponse toLine(DepreciationLine l) {
		return new LineResponse(l.getId(), l.getRunId(), l.getAssetId(),
				l.getMethod() == null ? null : l.getMethod().name(),
				l.getCost(), l.getSalvageValue(), l.getUsefulLifeMonths(), l.getInServiceDate(),
				l.getMonthsElapsed(), l.getMonthlyDepreciation(), l.getPeriodDepreciation(),
				l.getAccumulatedDepreciation(), l.getNetBookValue(),
				l.getUnitsProduced(), l.getTotalExpectedUnits(), l.getDecliningRate(),
				l.getStatus().name(), l.getSkipReason());
	}
}
