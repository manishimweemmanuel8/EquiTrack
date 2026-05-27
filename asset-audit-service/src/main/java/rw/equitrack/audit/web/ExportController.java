package rw.equitrack.audit.web;

import com.fasterxml.jackson.annotation.JsonFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import rw.equitrack.audit.export.ComplianceExportService;
import rw.equitrack.audit.export.CsvExporter;
import rw.equitrack.audit.export.PdfExporter;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

@RestController
@RequestMapping("/audit/exports")
public class ExportController {

	private final ComplianceExportService service;
	private final CsvExporter csv;
	private final PdfExporter pdf;

	public ExportController(ComplianceExportService service, CsvExporter csv, PdfExporter pdf) {
		this.service = service;
		this.csv = csv;
		this.pdf = pdf;
	}

	@GetMapping("/ifrs")
	public ResponseEntity<StreamingResponseBody> ifrs(
			@RequestHeader("X-Tenant-Id") UUID tenantId,
			@RequestParam @JsonFormat(pattern = "yyyy-MM") YearMonth period,
			@RequestParam(defaultValue = "csv") String format) {
		LocalDate periodStart = period.atDay(1);
		ComplianceExportService.ExportData data = service.gather(tenantId, periodStart);

		String fmt = format.toLowerCase();
		boolean isPdf = "pdf".equals(fmt);
		MediaType ct = isPdf ? MediaType.APPLICATION_PDF : MediaType.parseMediaType("text/csv");
		String ext = isPdf ? "pdf" : "csv";

		StreamingResponseBody body = out -> {
			if (isPdf) {
				pdf.write(out, tenantId, periodStart, data.lines(), data.latestEventByAsset());
			} else {
				csv.write(out, data.lines(), data.latestEventByAsset());
			}
		};

		String filename = "ifrs-export-" + period + "." + ext;
		return ResponseEntity.ok()
				.contentType(ct)
				.header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
				.body(body);
	}
}
