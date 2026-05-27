package rw.equitrack.assetcore.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import rw.equitrack.assetcore.domain.AssetTemplate;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AssetTemplateRepository extends JpaRepository<AssetTemplate, UUID> {

	Optional<AssetTemplate> findTopByCodeAndPublishedAtIsNotNullOrderBySchemaVersionDesc(String code);

	Optional<AssetTemplate> findTopByCodeOrderBySchemaVersionDesc(String code);

	List<AssetTemplate> findAllByOrderByCodeAscSchemaVersionDesc();
}
