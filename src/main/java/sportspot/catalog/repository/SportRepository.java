package sportspot.catalog.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import sportspot.catalog.entity.Sport;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface SportRepository extends JpaRepository<Sport, UUID> {
    boolean existsByCode(String code);
    Optional<Sport> findByCode(String code);
    boolean existsByName(String name);
    Optional<Sport> findByName(String name);
}