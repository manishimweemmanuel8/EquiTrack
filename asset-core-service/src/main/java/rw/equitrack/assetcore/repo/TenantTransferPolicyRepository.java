package rw.equitrack.assetcore.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import rw.equitrack.assetcore.domain.TenantTransferPolicy;

import java.util.UUID;

public interface TenantTransferPolicyRepository extends JpaRepository<TenantTransferPolicy, UUID> {
}
