package rw.equitrack.depreciation.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import rw.equitrack.depreciation.domain.DepreciationLine;
import rw.equitrack.depreciation.domain.LineStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ChecksumServiceTest {

	private final ChecksumService svc = new ChecksumService();
	private final ObjectMapper mapper = new ObjectMapper();

	private DepreciationLine line(String assetId) {
		DepreciationLine l = new DepreciationLine();
		l.setAssetId(UUID.fromString(assetId));
		l.setStatus(LineStatus.OK);
		l.setCost(new BigDecimal("1000.00"));
		l.setSalvageValue(new BigDecimal("0.00"));
		l.setUsefulLifeMonths(12);
		l.setInServiceDate(LocalDate.of(2025, 1, 1));
		l.setMonthsElapsed(6);
		l.setMonthlyDepreciation(new BigDecimal("83.33"));
		l.setPeriodDepreciation(new BigDecimal("83.33"));
		l.setAccumulatedDepreciation(new BigDecimal("500.00"));
		l.setNetBookValue(new BigDecimal("500.00"));
		return l;
	}

	@Test
	void identicalInputsProduceIdenticalChecksum() {
		ObjectNode snap = mapper.createObjectNode();
		snap.put("method", "STRAIGHT_LINE");
		snap.put("period", "2026-05-01");
		List<DepreciationLine> lines = List.of(
				line("00000000-0000-0000-0000-000000000001"),
				line("00000000-0000-0000-0000-000000000002"));
		String a = svc.compute(snap, lines);
		String b = svc.compute(snap, lines);
		assertThat(a).isEqualTo(b);
		assertThat(a).hasSize(64);
	}

	@Test
	void differentInputProducesDifferentChecksum() {
		ObjectNode snap = mapper.createObjectNode();
		snap.put("method", "STRAIGHT_LINE");
		List<DepreciationLine> base = List.of(line("00000000-0000-0000-0000-000000000001"));
		DepreciationLine changed = line("00000000-0000-0000-0000-000000000001");
		changed.setCost(new BigDecimal("9999.99"));
		String a = svc.compute(snap, base);
		String b = svc.compute(snap, List.of(changed));
		assertThat(a).isNotEqualTo(b);
	}
}
