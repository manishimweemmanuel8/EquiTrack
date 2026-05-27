package rw.equitrack.assetcore.repo;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import rw.equitrack.assetcore.domain.SyncOperation;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SyncOperationRepository extends JpaRepository<SyncOperation, UUID> {

	Optional<SyncOperation> findByIdempotencyKey(String idempotencyKey);

	List<SyncOperation> findByServerSeqGreaterThanOrderByServerSeqAsc(long serverSeq, Pageable pageable);
}
