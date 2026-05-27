package rw.equitrack.assetcore.web;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import rw.equitrack.assetcore.domain.AssetTemplate;
import rw.equitrack.assetcore.service.AssetTemplateService;
import rw.equitrack.assetcore.web.dto.AssetTemplateDtos.PublishRequest;
import rw.equitrack.assetcore.web.dto.AssetTemplateDtos.TemplateResponse;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/asset-templates")
public class AssetTemplateController {

	private final AssetTemplateService templates;

	public AssetTemplateController(AssetTemplateService templates) {
		this.templates = templates;
	}

	@PostMapping
	public ResponseEntity<TemplateResponse> publish(@Valid @RequestBody PublishRequest req) {
		AssetTemplate saved = templates.publish(req.code(), req.jsonSchema());
		return ResponseEntity.created(URI.create("/asset-templates/" + saved.getId()))
				.body(toResponse(saved));
	}

	@GetMapping
	public List<TemplateResponse> list() {
		return templates.list().stream().map(this::toResponse).toList();
	}

	@GetMapping("/{code}/latest")
	public ResponseEntity<TemplateResponse> latest(@PathVariable String code) {
		return templates.latestPublished(code)
				.map(t -> ResponseEntity.ok(toResponse(t)))
				.orElseGet(() -> ResponseEntity.notFound().build());
	}

	private TemplateResponse toResponse(AssetTemplate t) {
		return new TemplateResponse(t.getId(), t.getCode(), t.getSchemaVersion(),
				t.getJsonSchema(), t.getPublishedAt());
	}
}
