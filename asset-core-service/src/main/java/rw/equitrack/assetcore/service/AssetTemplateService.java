package rw.equitrack.assetcore.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.equitrack.assetcore.domain.AssetTemplate;
import rw.equitrack.assetcore.repo.AssetTemplateRepository;
import rw.equitrack.shared.tenant.TenantContext;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class AssetTemplateService {

	private final AssetTemplateRepository templates;

	public AssetTemplateService(AssetTemplateRepository templates) {
		this.templates = templates;
	}

	@Transactional
	public AssetTemplate publish(String code, JsonNode jsonSchema) {
		int nextVersion = templates.findTopByCodeOrderBySchemaVersionDesc(code)
				.map(t -> t.getSchemaVersion() + 1)
				.orElse(1);
		AssetTemplate t = new AssetTemplate();
		t.setTenantId(TenantContext.get());
		t.setCode(code);
		t.setSchemaVersion(nextVersion);
		t.setJsonSchema(jsonSchema);
		t.setPublishedAt(OffsetDateTime.now());
		return templates.save(t);
	}

	@Transactional(readOnly = true)
	public Optional<AssetTemplate> latestPublished(String code) {
		return templates.findTopByCodeAndPublishedAtIsNotNullOrderBySchemaVersionDesc(code);
	}

	@Transactional(readOnly = true)
	public List<AssetTemplate> list() {
		return templates.findAllByOrderByCodeAscSchemaVersionDesc();
	}
}
