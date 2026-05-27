package rw.equitrack.depreciation.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Component;
import rw.equitrack.depreciation.client.AssetCoreClient;
import rw.equitrack.depreciation.domain.DepreciationMethod;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Pulls IN_SERVICE assets and freezes their depreciation-relevant inputs
 * into a deterministic, sorted snapshot. The snapshot — not the live data —
 * is what depreciation lines are computed from, so re-running the same
 * snapshot yields the same checksum.
 *
 * Per-asset depreciation method is read from the asset's dynamic attributes
 * (key {@code depreciationMethod}); falls back to STRAIGHT_LINE when missing
 * so existing assets continue to work without a data migration.
 */
@Component
public class SnapshotBuilder {

	private static final String[] REQUIRED_KEYS = {"cost", "salvageValue", "usefulLifeMonths", "inServiceDate"};
	private static final int PAGE_SIZE = 100;

	private final AssetCoreClient assetCore;
	private final ObjectMapper mapper;

	public SnapshotBuilder(AssetCoreClient assetCore, ObjectMapper mapper) {
		this.assetCore = assetCore;
		this.mapper = mapper;
	}

	public Snapshot build(UUID orgNodeId, LocalDate period) {
		List<AssetInput> inputs = new ArrayList<>();
		int page = 0;
		while (true) {
			List<AssetCoreClient.AssetDto> batch = assetCore.listAssets(orgNodeId, page, PAGE_SIZE);
			if (batch.isEmpty()) break;
			for (AssetCoreClient.AssetDto a : batch) {
				if (!"IN_SERVICE".equals(a.lifecycleStatus())) continue;
				inputs.add(extract(a));
			}
			if (batch.size() < PAGE_SIZE) break;
			page++;
		}
		inputs.sort(Comparator.comparing(i -> i.assetId.toString()));
		return new Snapshot(orgNodeId, period, inputs);
	}

	private AssetInput extract(AssetCoreClient.AssetDto a) {
		JsonNode attrs = a.attributes();
		BigDecimal cost = decimal(attrs, "cost");
		BigDecimal salvage = decimal(attrs, "salvageValue");
		Integer ulm = integer(attrs, "usefulLifeMonths");
		LocalDate inServ = date(attrs, "inServiceDate");
		DepreciationMethod method = method(attrs);
		BigDecimal decliningRate = decimal(attrs, "decliningRate");
		BigDecimal totalExpectedUnits = decimal(attrs, "totalExpectedUnits");
		String missing = collectMissing(attrs);
		return new AssetInput(a.id(), method, cost, salvage, ulm, inServ, decliningRate, totalExpectedUnits, missing);
	}

	private static DepreciationMethod method(JsonNode attrs) {
		if (attrs == null) return DepreciationMethod.STRAIGHT_LINE;
		JsonNode v = attrs.get("depreciationMethod");
		if (v == null || v.isNull()) return DepreciationMethod.STRAIGHT_LINE;
		try { return DepreciationMethod.valueOf(v.asText()); }
		catch (IllegalArgumentException e) { return DepreciationMethod.STRAIGHT_LINE; }
	}

	private static String collectMissing(JsonNode attrs) {
		if (attrs == null || attrs.isNull()) return "attributes missing";
		List<String> miss = new ArrayList<>();
		for (String k : REQUIRED_KEYS) {
			JsonNode v = attrs.get(k);
			if (v == null || v.isNull()) miss.add(k);
		}
		return miss.isEmpty() ? null : String.join(",", miss);
	}

	private static BigDecimal decimal(JsonNode attrs, String key) {
		if (attrs == null) return null;
		JsonNode v = attrs.get(key);
		if (v == null || v.isNull()) return null;
		try { return new BigDecimal(v.asText()); } catch (NumberFormatException e) { return null; }
	}

	private static Integer integer(JsonNode attrs, String key) {
		if (attrs == null) return null;
		JsonNode v = attrs.get(key);
		if (v == null || v.isNull()) return null;
		try { return Integer.valueOf(v.asText()); } catch (NumberFormatException e) { return null; }
	}

	private static LocalDate date(JsonNode attrs, String key) {
		if (attrs == null) return null;
		JsonNode v = attrs.get(key);
		if (v == null || v.isNull()) return null;
		try { return LocalDate.parse(v.asText()); } catch (Exception e) { return null; }
	}

	public JsonNode toJson(Snapshot s) {
		ObjectNode root = mapper.createObjectNode();
		root.put("period", s.period().toString());
		root.put("orgNodeId", s.orgNodeId() == null ? null : s.orgNodeId().toString());
		ArrayNode arr = root.putArray("assets");
		for (AssetInput i : s.inputs()) {
			ObjectNode n = arr.addObject();
			n.put("assetId", i.assetId().toString());
			n.put("method", i.method().name());
			n.put("cost", i.cost() == null ? null : i.cost().toPlainString());
			n.put("salvageValue", i.salvageValue() == null ? null : i.salvageValue().toPlainString());
			n.put("usefulLifeMonths", i.usefulLifeMonths());
			n.put("inServiceDate", i.inServiceDate() == null ? null : i.inServiceDate().toString());
			n.put("decliningRate", i.decliningRate() == null ? null : i.decliningRate().toPlainString());
			n.put("totalExpectedUnits", i.totalExpectedUnits() == null ? null : i.totalExpectedUnits().toPlainString());
			if (i.missing() != null) n.put("missing", i.missing());
		}
		return root;
	}

	public record AssetInput(
			UUID assetId,
			DepreciationMethod method,
			BigDecimal cost,
			BigDecimal salvageValue,
			Integer usefulLifeMonths,
			LocalDate inServiceDate,
			BigDecimal decliningRate,
			BigDecimal totalExpectedUnits,
			String missing
	) {}

	public record Snapshot(UUID orgNodeId, LocalDate period, List<AssetInput> inputs) {}
}
