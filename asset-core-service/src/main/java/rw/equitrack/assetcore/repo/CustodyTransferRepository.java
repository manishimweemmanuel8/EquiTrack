package rw.equitrack.assetcore.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import rw.equitrack.assetcore.domain.CustodyTransfer;
import rw.equitrack.assetcore.domain.CustodyTransferStatus;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CustodyTransferRepository extends JpaRepository<CustodyTransfer, UUID> {

	Optional<CustodyTransfer> findFirstByAssetIdAndStatus(UUID assetId, CustodyTransferStatus status);

	List<CustodyTransfer> findAllByTargetOrgNodeIdInAndStatus(List<UUID> targets, CustodyTransferStatus status);

	List<CustodyTransfer> findAllByStatus(CustodyTransferStatus status);

	@Query("select t from CustodyTransfer t where t.status = :status and t.expiresAt < :now")
	List<CustodyTransfer> findExpired(@Param("status") CustodyTransferStatus status,
	                                  @Param("now") OffsetDateTime now);
}
