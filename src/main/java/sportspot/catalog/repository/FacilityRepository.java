package sportspot.catalog.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import sportspot.catalog.entity.Facility;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface FacilityRepository extends JpaRepository<Facility, UUID> {
    boolean existsByName(String name);

    @Query("""
            SELECT DISTINCT f
            FROM Facility f
            LEFT JOIN FETCH f.sports s
            WHERE f.active = true
              AND (:indoor IS NULL OR f.indoor = :indoor)
              AND (
                    :sport IS NULL
                    OR UPPER(s.code) = UPPER(:sport)
                    OR LOWER(s.name) = LOWER(:sport)
                  )
            ORDER BY f.name ASC
            """)
    List<Facility> findActiveFacilities(
            @Param("sport") String sport,
            @Param("indoor") Boolean indoor
    );

    @Query("""
            SELECT DISTINCT f
            FROM Facility f
            LEFT JOIN FETCH f.sports
            LEFT JOIN FETCH f.owner
            WHERE f.id = :id AND f.active = true
            """)
    Optional<Facility> findActiveByIdWithDetails(@Param("id") UUID id);
}
