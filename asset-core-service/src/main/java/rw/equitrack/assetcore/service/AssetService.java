package rw.equitrack.assetcore.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import rw.equitrack.assetcore.domain.Asset;
import rw.equitrack.assetcore.domain.AssetLifecycle;
import rw.equitrack.assetcore.domain.AssetPicture;
import rw.equitrack.assetcore.domain.AssetTemplate;
import rw.equitrack.assetcore.media.MediaClient;
import rw.equitrack.assetcore.repo.AssetRepository;
import rw.equitrack.assetcore.repo.OrgNodeLookupRepository;
import rw.equitrack.shared.tenant.TenantContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class AssetService {

	private final AssetRepository assets;
	private final AssetTemplateService templateService;
	private final JsonSchemaValidationService validator;
	private final OrgNodeLookupRepository orgNodes;
	private final MediaClient media;
	private final AssetLifecycleService lifecycle;

	public AssetService(AssetRepository assets,
	                    AssetTemplateService templateService,
	                    JsonSchemaValidationService validator,
	                    OrgNodeLookupRepository orgNodes,
	                    MediaClient media,
	                    AssetLifecycleService lifecycle) {
		this.assets = assets;
		this.templateService = templateService;
		this.validator = validator;
		this.orgNodes = orgNodes;
		this.media = media;
		this.lifecycle = lifecycle;
	}

	@Transactional
	public Asset create(UUID orgNodeId, String templateCode, JsonNode attributes, MultipartFile[] pictures) {
		if (pictures == null || pictures.length == 0) {
			throw new MissingPictureException();
		}
		UUID tenantId = TenantContext.get();
		if (!orgNodes.existsForTenant(orgNodeId, tenantId)) {
			throw new OrgNodeNotFoundException(orgNodeId);
		}
		AssetTemplate template = templateService.latestPublished(templateCode)
				.orElseThrow(() -> new TemplateNotFoundException(templateCode));
		validator.validate(template.getId(), template.getSchemaVersion(),
				template.getJsonSchema(), attributes);

		List<MediaClient.StoredObject> uploaded = media.upload(MediaClient.ASSET_PICTURES, pictures);
		try {
			Asset a = new Asset();
			a.setTenantId(tenantId);
			a.setOrgNodeId(orgNodeId);
			a.setTemplateId(template.getId());
			a.setTemplateVersion(template.getSchemaVersion());
			a.setAttributes(attributes);
			a.setLifecycleStatus(AssetLifecycle.REGISTERED);

			List<AssetPicture> pics = new ArrayList<>();
			for (int i = 0; i < uploaded.size(); i++) {
				MediaClient.StoredObject obj = uploaded.get(i);
				AssetPicture p = new AssetPicture();
				p.setAsset(a);
				p.setTenantId(tenantId);
				p.setObjectKey(obj.key());
				p.setContentType(obj.contentType());
				p.setSizeBytes(obj.sizeBytes());
				p.setPrimary(i == 0);
				pics.add(p);
			}
			a.setPictures(pics);
			Asset saved = assets.save(a);
			lifecycle.publishTransition(saved, null, AssetLifecycle.REGISTERED, "asset registered", null);
			return saved;
		} catch (RuntimeException ex) {
			for (MediaClient.StoredObject obj : uploaded) {
				media.deleteQuietly(MediaClient.ASSET_PICTURES, obj.key());
			}
			throw ex;
		}
	}

	@Transactional
	public Asset createFromKeys(UUID orgNodeId, String templateCode, JsonNode attributes, List<String> pictureKeys) {
		if (pictureKeys == null || pictureKeys.isEmpty()) {
			throw new MissingPictureException();
		}
		for (String key : pictureKeys) {
			if (!media.exists(MediaClient.ASSET_PICTURES, key)) {
				throw new IllegalArgumentException("pictureKey not found in asset-pictures bucket: " + key);
			}
		}
		UUID tenantId = TenantContext.get();
		if (!orgNodes.existsForTenant(orgNodeId, tenantId)) {
			throw new OrgNodeNotFoundException(orgNodeId);
		}
		AssetTemplate template = templateService.latestPublished(templateCode)
				.orElseThrow(() -> new TemplateNotFoundException(templateCode));
		validator.validate(template.getId(), template.getSchemaVersion(),
				template.getJsonSchema(), attributes);

		Asset a = new Asset();
		a.setTenantId(tenantId);
		a.setOrgNodeId(orgNodeId);
		a.setTemplateId(template.getId());
		a.setTemplateVersion(template.getSchemaVersion());
		a.setAttributes(attributes);
		a.setLifecycleStatus(AssetLifecycle.REGISTERED);

		List<AssetPicture> pics = new ArrayList<>();
		for (int i = 0; i < pictureKeys.size(); i++) {
			String key = pictureKeys.get(i);
			AssetPicture p = new AssetPicture();
			p.setAsset(a);
			p.setTenantId(tenantId);
			p.setObjectKey(key);
			p.setPrimary(i == 0);
			pics.add(p);
		}
		a.setPictures(pics);
		Asset saved = assets.save(a);
		lifecycle.publishTransition(saved, null, AssetLifecycle.REGISTERED, "asset registered", null);
		return saved;
	}

	@Transactional(readOnly = true)
	public Page<Asset> listByNode(UUID orgNodeId, Pageable pageable) {
		return assets.findAllByOrgNodeId(orgNodeId, pageable);
	}

	@Transactional(readOnly = true)
	public Optional<Asset> get(UUID id) {
		return assets.findById(id);
	}

	@Transactional(readOnly = true)
	public List<Asset> findWithinBoundary(UUID orgNodeId) {
		UUID tenantId = TenantContext.get();
		if (!orgNodes.existsForTenant(orgNodeId, tenantId)) {
			throw new OrgNodeNotFoundException(orgNodeId);
		}
		List<UUID> ids = orgNodes.findAssetIdsWithinBoundary(orgNodeId, tenantId);
		return ids.isEmpty() ? List.of() : assets.findAllById(ids);
	}
}
