package rw.equitrack.organization.web;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import rw.equitrack.organization.domain.OrgNode;
import rw.equitrack.organization.domain.OrgNodeMember;
import rw.equitrack.organization.events.OrganizationEventPublisher;
import rw.equitrack.organization.repo.OrgNodeMemberRepository;
import rw.equitrack.organization.repo.OrgNodeRepository;
import rw.equitrack.organization.web.dto.MemberDtos.AssignMemberRequest;
import rw.equitrack.organization.web.dto.MemberDtos.MemberResponse;
import rw.equitrack.shared.tenant.TenantContext;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/org-nodes/{nodeId}/members")
public class MemberController {

	private final OrgNodeRepository nodes;
	private final OrgNodeMemberRepository members;
	private final OrganizationEventPublisher events;

	public MemberController(OrgNodeRepository nodes,
	                        OrgNodeMemberRepository members,
	                        OrganizationEventPublisher events) {
		this.nodes = nodes;
		this.members = members;
		this.events = events;
	}

	@GetMapping
	public List<MemberResponse> list(@PathVariable UUID nodeId) {
		OrgNode node = loadNode(nodeId);
		return members.findByNodeIdOrderByAssignedAtAsc(node.getId()).stream()
				.map(MemberController::toResponse).toList();
	}

	@PostMapping
	@Transactional
	public ResponseEntity<MemberResponse> assign(@PathVariable UUID nodeId,
	                                             @Valid @RequestBody AssignMemberRequest req) {
		OrgNode node = loadNode(nodeId);
		members.findByNodeIdAndUserId(node.getId(), req.userId()).ifPresent(m -> {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "User already a member");
		});
		OrgNodeMember m = new OrgNodeMember();
		m.setId(UUID.randomUUID());
		m.setTenantId(node.getTenantId());
		m.setNodeId(node.getId());
		m.setUserId(req.userId());
		m.setRoleId(req.roleId());
		m.setAssignedAt(Instant.now());
		// assignedBy: omitted — to be wired from JWT once gateway forwards subject as header
		OrgNodeMember saved = members.save(m);
		events.memberAssigned(node.getTenantId(), node.getId(), saved.getUserId(), saved.getRoleId());
		return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(saved));
	}

	@DeleteMapping("/{memberId}")
	@Transactional
	public ResponseEntity<Void> remove(@PathVariable UUID nodeId, @PathVariable UUID memberId) {
		OrgNode node = loadNode(nodeId);
		OrgNodeMember m = members.findById(memberId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		if (!m.getNodeId().equals(node.getId())) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND);
		}
		members.delete(m);
		events.memberRemoved(node.getTenantId(), node.getId(), m.getUserId());
		return ResponseEntity.noContent().build();
	}

	private OrgNode loadNode(UUID nodeId) {
		UUID tenantId = TenantContext.get();
		OrgNode node = nodes.findById(nodeId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		if (tenantId != null && !node.getTenantId().equals(tenantId)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}
		return node;
	}

	private static MemberResponse toResponse(OrgNodeMember m) {
		return new MemberResponse(m.getId(), m.getNodeId(), m.getUserId(), m.getRoleId(),
				m.getAssignedAt(), m.getAssignedBy());
	}
}
