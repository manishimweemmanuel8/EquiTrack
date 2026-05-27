package rw.equitrack.assetcore.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import rw.equitrack.assetcore.domain.SyncDevice;

import java.util.UUID;

public interface SyncDeviceRepository extends JpaRepository<SyncDevice, UUID> {
}
