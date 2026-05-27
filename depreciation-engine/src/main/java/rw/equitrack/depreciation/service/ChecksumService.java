package rw.equitrack.depreciation.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Component;
import rw.equitrack.depreciation.domain.DepreciationLine;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;

/**
 * Deterministic SHA-256 checksum over the snapshot + computed line outputs.
 * Uses a canonical JSON form (sorted keys, plain decimals, ISO dates) so two
 * runs with identical inputs produce byte-identical hash material.
 */
@Component
public class ChecksumService {

	private static final ObjectMapper CANONICAL = JsonMapper.builder()
			.enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
			.configure(com.fasterxml.jackson.databind.MapperFeature.SORT_PROPERTIES_ALPHABETICALLY, true)
			.build();

	public String compute(com.fasterxml.jackson.databind.JsonNode snapshotJson, List<DepreciationLine> orderedLines) {
		try {
			ObjectNode root = CANONICAL.createObjectNode();
			root.set("snapshot", snapshotJson);
			ArrayNode lines = root.putArray("lines");
			for (DepreciationLine l : orderedLines) {
				ObjectNode n = lines.addObject();
				n.put("assetId", l.getAssetId().toString());
				n.put("method", l.getMethod() == null ? null : l.getMethod().name());
				n.put("status", l.getStatus().name());
				if (l.getSkipReason() != null) n.put("skipReason", l.getSkipReason());
				n.put("cost", l.getCost() == null ? null : l.getCost().toPlainString());
				n.put("salvageValue", l.getSalvageValue() == null ? null : l.getSalvageValue().toPlainString());
				n.put("usefulLifeMonths", l.getUsefulLifeMonths());
				n.put("inServiceDate", l.getInServiceDate() == null ? null : l.getInServiceDate().toString());
				n.put("monthsElapsed", l.getMonthsElapsed());
				n.put("monthlyDepreciation", l.getMonthlyDepreciation() == null ? null : l.getMonthlyDepreciation().toPlainString());
				n.put("periodDepreciation", l.getPeriodDepreciation() == null ? null : l.getPeriodDepreciation().toPlainString());
				n.put("accumulatedDepreciation", l.getAccumulatedDepreciation() == null ? null : l.getAccumulatedDepreciation().toPlainString());
				n.put("netBookValue", l.getNetBookValue() == null ? null : l.getNetBookValue().toPlainString());
				n.put("unitsProduced", l.getUnitsProduced() == null ? null : l.getUnitsProduced().toPlainString());
				n.put("totalExpectedUnits", l.getTotalExpectedUnits() == null ? null : l.getTotalExpectedUnits().toPlainString());
				n.put("decliningRate", l.getDecliningRate() == null ? null : l.getDecliningRate().toPlainString());
			}
			byte[] bytes = CANONICAL.writeValueAsBytes(root);
			MessageDigest md = MessageDigest.getInstance("SHA-256");
			byte[] hash = md.digest(bytes);
			StringBuilder sb = new StringBuilder(hash.length * 2);
			for (byte b : hash) sb.append(String.format("%02x", b));
			return sb.toString();
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("SHA-256 unavailable", e);
		} catch (Exception e) {
			throw new IllegalStateException("checksum serialization failed", e);
		}
	}

	public byte[] canonicalBytes(Object node) {
		try {
			return CANONICAL.writeValueAsString(node).getBytes(StandardCharsets.UTF_8);
		} catch (Exception e) {
			throw new IllegalStateException("canonicalization failed", e);
		}
	}
}
