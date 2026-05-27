package rw.equitrack.assetcore.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import rw.equitrack.assetcore.domain.Custody;

import java.util.UUID;

public interface CustodyRepository extends JpaRepository<Custody, UUID> {
}
