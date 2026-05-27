package rw.equitrack.assetcore.repo;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import rw.equitrack.assetcore.domain.Asset;

import java.util.UUID;

public interface AssetRepository extends JpaRepository<Asset, UUID> {

	Page<Asset> findAllByOrgNodeId(UUID orgNodeId, Pageable pageable);
}
