package rw.equitrack.audit.export;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.springframework.stereotype.Component;
import rw.equitrack.audit.domain.AuditEvent;
import rw.equitrack.audit.domain.DepreciationLineDoc;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@Component
public class CsvExporter {

	private static final String[] HEADERS = {
			"tenantId", "assetId", "period", "method",
			"cost", "salvageValue", "periodDepreciation",
			"accumulatedDepreciation", "netBookValue",
			"lastLifecycleStatus", "lastTransitionAt"
	};

	public void write(OutputStream out,
	                  List<DepreciationLineDoc> lines,
	                  Map<java.util.UUID, AuditEvent> latestEventByAsset) throws IOException {
		try (CSVPrinter printer = new CSVPrinter(
				new OutputStreamWriter(out, StandardCharsets.UTF_8),
				CSVFormat.DEFAULT.builder().setHeader(HEADERS).build())) {
			for (DepreciationLineDoc d : lines) {
				AuditEvent ev = latestEventByAsset.get(d.getAssetId());
				printer.printRecord(
						d.getTenantId(),
						d.getAssetId(),
						d.getPeriod(),
						d.getMethod(),
						d.getCost(),
						d.getSalvageValue(),
						d.getPeriodDepreciation(),
						d.getAccumulatedDepreciation(),
						d.getNetBookValue(),
						ev == null ? null : ev.getToStatus(),
						ev == null || ev.getOccurredAt() == null
								? null : ev.getOccurredAt().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
			}
			printer.flush();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
