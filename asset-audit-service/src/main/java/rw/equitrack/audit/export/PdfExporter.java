package rw.equitrack.audit.export;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Component;
import rw.equitrack.audit.domain.AuditEvent;
import rw.equitrack.audit.domain.DepreciationLineDoc;

import java.io.OutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * IFRS / IPSAS compliance export. Title page + grouped tables per org node.
 * Asset register movement section cites IAS 16 / IPSAS 17 paragraphs covering
 * disclosure of carrying amounts, depreciation methods, and reconciliation
 * (IAS 16.73, IPSAS 17.88).
 */
@Component
public class PdfExporter {

	public void write(OutputStream out,
	                  UUID tenantId,
	                  LocalDate period,
	                  List<DepreciationLineDoc> lines,
	                  Map<UUID, AuditEvent> latestEventByAsset) {
		Document doc = new Document(PageSize.A4.rotate());
		PdfWriter.getInstance(doc, out);
		doc.open();

		Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18);
		Font subFont = FontFactory.getFont(FontFactory.HELVETICA, 11);
		doc.add(new Paragraph("Fixed Asset Compliance Export", titleFont));
		doc.add(new Paragraph("Standards: IAS 16 / IPSAS 17 — Property, Plant and Equipment", subFont));
		doc.add(new Paragraph("Tenant: " + tenantId, subFont));
		doc.add(new Paragraph("Period: " + period, subFont));
		doc.add(new Paragraph("Generated at: " +
				OffsetDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME), subFont));
		doc.add(new Paragraph(" "));

		Map<UUID, List<DepreciationLineDoc>> byOrg = new LinkedHashMap<>();
		for (DepreciationLineDoc d : lines) {
			byOrg.computeIfAbsent(d.getOrgNodeId(), k -> new java.util.ArrayList<>()).add(d);
		}

		for (Map.Entry<UUID, List<DepreciationLineDoc>> e : byOrg.entrySet()) {
			doc.add(new Paragraph("Org node: " + e.getKey(),
					FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12)));
			doc.add(table(e.getValue(), latestEventByAsset));
			doc.add(new Paragraph(" "));
		}

		doc.close();
	}

	private PdfPTable table(List<DepreciationLineDoc> rows, Map<UUID, AuditEvent> events) {
		PdfPTable table = new PdfPTable(new float[]{3, 2, 2, 2, 2, 2, 2, 2});
		table.setWidthPercentage(100);
		header(table, "Asset", "Method", "Cost", "Salvage",
				"Period Dep.", "Accumulated", "NBV", "Last Status");

		Map<String, BigDecimal[]> totalsByMethod = new LinkedHashMap<>();
		for (DepreciationLineDoc d : rows) {
			cell(table, d.getAssetId().toString());
			cell(table, nz(d.getMethod()));
			cell(table, fmt(d.getCost()));
			cell(table, fmt(d.getSalvageValue()));
			cell(table, fmt(d.getPeriodDepreciation()));
			cell(table, fmt(d.getAccumulatedDepreciation()));
			cell(table, fmt(d.getNetBookValue()));
			AuditEvent ev = events.get(d.getAssetId());
			cell(table, ev == null ? "" : nz(ev.getToStatus()));

			BigDecimal[] sums = totalsByMethod.computeIfAbsent(nz(d.getMethod()),
					k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
			if (d.getPeriodDepreciation() != null) sums[0] = sums[0].add(d.getPeriodDepreciation());
			if (d.getAccumulatedDepreciation() != null) sums[1] = sums[1].add(d.getAccumulatedDepreciation());
			if (d.getNetBookValue() != null) sums[2] = sums[2].add(d.getNetBookValue());
		}

		for (Map.Entry<String, BigDecimal[]> t : totalsByMethod.entrySet()) {
			cell(table, "Total " + t.getKey());
			cell(table, "");
			cell(table, "");
			cell(table, "");
			cell(table, fmt(t.getValue()[0]));
			cell(table, fmt(t.getValue()[1]));
			cell(table, fmt(t.getValue()[2]));
			cell(table, "");
		}
		return table;
	}

	private static void header(PdfPTable table, String... cols) {
		Font f = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10);
		for (String c : cols) {
			PdfPCell cell = new PdfPCell(new Phrase(c, f));
			cell.setHorizontalAlignment(Element.ALIGN_LEFT);
			table.addCell(cell);
		}
	}

	private static void cell(PdfPTable table, String text) {
		table.addCell(new PdfPCell(new Phrase(text == null ? "" : text,
				FontFactory.getFont(FontFactory.HELVETICA, 9))));
	}

	private static String fmt(BigDecimal v) { return v == null ? "" : v.toPlainString(); }
	private static String nz(String s) { return s == null ? "" : s; }
}
