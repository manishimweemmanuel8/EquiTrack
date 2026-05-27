package rw.equitrack.organization.web;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.jdbc.core.JdbcTemplate;
import rw.equitrack.organization.domain.OrgNode;
import rw.equitrack.organization.events.OrganizationEventPublisher;
import rw.equitrack.organization.repo.OrgNodeMemberRepository;
import rw.equitrack.organization.repo.OrgNodeRepository;
import rw.equitrack.organization.web.dto.OrgNodeDtos.CreateNodeRequest;
import rw.equitrack.organization.web.dto.OrgNodeDtos.MoveNodeRequest;
import rw.equitrack.organization.web.dto.OrgNodeDtos.NodeResponse;
import rw.equitrack.organization.web.dto.OrgNodeDtos.UpdateNodeRequest;
import rw.equitrack.shared.tenant.ScopeContext;
import rw.equitrack.shared.tenant.TenantContext;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/org-nodes")
public class OrgNodeController {

	private final OrgNodeRepository nodes;
	private final OrgNodeMemberRepository members;
	private final OrganizationEventPublisher events;
	private final JdbcTemplate jdbc;

	public OrgNodeController(OrgNodeRepository nodes,
	                         OrgNodeMemberRepository members,
	                         OrganizationEventPublisher events,
	                         JdbcTemplate jdbc) {
		this.nodes = nodes;
		this.members = members;
		this.events = events;
		this.jdbc = jdbc;
	}

	@GetMapping("/geojson")
	public java.util.Map<String, Object> geojson(@RequestParam(required = false) String root) {
		UUID tenantId = TenantContext.get();
		String sql =
				"SELECT id, code, name, path::text, " +
				"  ST_AsGeoJSON(boundary)::text AS boundary, " +
				"  ST_AsGeoJSON(centroid)::text AS centroid " +
				"FROM organization.org_node " +
				"WHERE tenant_id = ? AND boundary IS NOT NULL " +
				(root == null || root.isBlank() ? "" : "  AND path <@ ?::ltree ");
		Object[] args = (root == null || root.isBlank())
				? new Object[]{tenantId}
				: new Object[]{tenantId, root};
		List<java.util.Map<String, Object>> features = jdbc.query(sql, (rs, n) -> {
			java.util.Map<String, Object> props = new java.util.LinkedHashMap<>();
			props.put("id", rs.getObject("id"));
			props.put("code", rs.getString("code"));
			props.put("name", rs.getString("name"));
			props.put("path", rs.getString("path"));
			String boundary = rs.getString("boundary");
			java.util.Map<String, Object> feature = new java.util.LinkedHashMap<>();
			feature.put("type", "Feature");
			feature.put("properties", props);
			try {
				feature.put("geometry", new com.fasterxml.jackson.databind.ObjectMapper()
						.readTree(boundary));
			} catch (Exception e) {
				feature.put("geometry", null);
			}
			return feature;
		}, args);
		return java.util.Map.of("type", "FeatureCollection", "features", features);
	}

	@PostMapping
	@Transactional
	public ResponseEntity<NodeResponse> create(@Valid @RequestBody CreateNodeRequest req) {
		UUID tenantId = TenantContext.get();
		String path;
		if (req.parentId() == null) {
			path = sanitize(req.code());
		} else {
			OrgNode parent = nodes.findById(req.parentId())
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Parent not found"));
			if (!parent.getTenantId().equals(tenantId)) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
			}
			if (parent.getArchivedAt() != null) {
				throw new ResponseStatusException(HttpStatus.CONFLICT, "Parent is archived");
			}
			path = parent.getPath() + "." + sanitize(req.code());
		}
		OrgNode node = new OrgNode();
		node.setTenantId(tenantId);
		node.setParentId(req.parentId());
		node.setTierId(req.tierId());
		node.setCode(req.code());
		node.setName(req.name());
		node.setPath(path);
		OrgNode saved = nodes.save(node);
		events.nodeCreated(tenantId, saved.getId(), saved.getPath());
		return ResponseEntity.created(URI.create("/org-nodes/" + saved.getId())).body(toResponse(saved));
	}

	@GetMapping("/{id}")
	public ResponseEntity<NodeResponse> get(@PathVariable UUID id) {
		OrgNode node = loadOwned(id);
		return ResponseEntity.ok(toResponse(node));
	}

	@PutMapping("/{id}")
	@Transactional
	public ResponseEntity<NodeResponse> update(@PathVariable UUID id,
	                                           @Valid @RequestBody UpdateNodeRequest req) {
		OrgNode node = loadOwned(id);
		node.setName(req.name());
		return ResponseEntity.ok(toResponse(nodes.save(node)));
	}

	@PatchMapping("/{id}/move")
	@Transactional
	public ResponseEntity<NodeResponse> move(@PathVariable UUID id,
	                                         @Valid @RequestBody MoveNodeRequest req) {
		UUID tenantId = TenantContext.get();
		OrgNode node = nodes.findById(id).orElse(null);
		if (node == null || !node.getTenantId().equals(tenantId)) {
			return ResponseEntity.status(node == null ? 404 : 403).build();
		}
		OrgNode newParent = nodes.findById(req.newParentId()).orElse(null);
		if (newParent == null || !newParent.getTenantId().equals(tenantId)) {
			return ResponseEntity.status(newParent == null ? 404 : 403).build();
		}
		String oldPrefix = node.getPath();
		String newPrefix = newParent.getPath() + "." + sanitize(node.getCode());
		nodes.rewriteSubtreePaths(oldPrefix, newPrefix);
		OrgNode reloaded = nodes.findById(id).orElseThrow();
		reloaded.setParentId(newParent.getId());
		events.nodeMoved(tenantId, id, oldPrefix, newPrefix);
		return ResponseEntity.ok(toResponse(reloaded));
	}

	@PostMapping("/{id}/archive")
	@Transactional
	public ResponseEntity<NodeResponse> archive(@PathVariable UUID id) {
		OrgNode node = loadOwned(id);
		if (node.getArchivedAt() == null) {
			node.setArchivedAt(Instant.now());
			nodes.save(node);
			events.nodeArchived(node.getTenantId(), node.getId(), node.getPath());
		}
		return ResponseEntity.ok(toResponse(node));
	}

	@DeleteMapping("/{id}")
	@Transactional
	public ResponseEntity<Void> delete(@PathVariable UUID id) {
		OrgNode node = loadOwned(id);
		if (nodes.countByParentId(id) > 0) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Node has children");
		}
		if (members.countByNodeId(id) > 0) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Node has members");
		}
		nodes.delete(node);
		events.nodeDeleted(node.getTenantId(), node.getId(), node.getPath());
		return ResponseEntity.noContent().build();
	}

	@GetMapping
	public ResponseEntity<List<NodeResponse>> subtree(@RequestParam(required = false) String root,
	                                                  @RequestParam(required = false) String path) {
		if (path != null && !path.isBlank()) {
			UUID tenantId = TenantContext.get();
			return nodes.findByTenantIdAndPath(tenantId, path)
					.map(n -> ResponseEntity.ok(List.of(toResponse(n))))
					.orElseGet(() -> ResponseEntity.ok(List.of()));
		}
		if (root == null || root.isBlank()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "root or path required");
		}
		List<String> scopes = ScopeContext.get();
		if (!scopes.isEmpty() && !ScopeContext.covers(root)) {
			return ResponseEntity.status(403).build();
		}
		return ResponseEntity.ok(nodes.findDescendantsOf(root).stream().map(this::toResponse).toList());
	}

	private OrgNode loadOwned(UUID id) {
		UUID tenantId = TenantContext.get();
		OrgNode node = nodes.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		if (tenantId != null && !node.getTenantId().equals(tenantId)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}
		return node;
	}

	private NodeResponse toResponse(OrgNode n) {
		return new NodeResponse(n.getId(), n.getParentId(), n.getTierId(),
				n.getCode(), n.getName(), n.getPath(), n.getArchivedAt());
	}

	private String sanitize(String code) {
		return code.toLowerCase().replaceAll("[^a-z0-9_]", "_");
	}
}
