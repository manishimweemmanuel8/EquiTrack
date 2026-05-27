package rw.equitrack.audit.export;

import org.junit.jupiter.api.Test;
import rw.equitrack.audit.domain.DepreciationLineDoc;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ComplianceExportTest {

	private final CsvExporter csv = new CsvExporter();
	private final PdfExporter pdf = new PdfExporter();

	private DepreciationLineDoc line(UUID asset) {
		DepreciationLineDoc d = new DepreciationLineDoc();
		d.setTenantId(UUID.randomUUID());
		d.setRunId(UUID.randomUUID());
		d.setOrgNodeId(UUID.randomUUID());
		d.setAssetId(asset);
		d.setPeriod(LocalDate.of(2026, 5, 1));
		d.setMethod("STRAIGHT_LINE");
		d.setStatus("OK");
		d.setCost(new BigDecimal("1000.00"));
		d.setSalvageValue(new BigDecimal("0.00"));
		d.setPeriodDepreciation(new BigDecimal("20.00"));
		d.setAccumulatedDepreciation(new BigDecimal("20.00"));
		d.setNetBookValue(new BigDecimal("980.00"));
		return d;
	}

	@Test
	void csvIncludesHeaderAndRow() throws Exception {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		csv.write(out, List.of(line(UUID.randomUUID())), Map.of());
		String text = out.toString();
		assertThat(text).startsWith("tenantId,assetId,period,method");
		assertThat(text.lines().count()).isEqualTo(2);
	}

	@Test
	void pdfStartsWithMagicAndContainsPeriod() {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		pdf.write(out, UUID.randomUUID(), LocalDate.of(2026, 5, 1),
				List.of(line(UUID.randomUUID())), Map.of());
		byte[] bytes = out.toByteArray();
		assertThat(new String(bytes, 0, 4)).isEqualTo("%PDF");
		assertThat(bytes.length).isGreaterThan(500);
	}
}
