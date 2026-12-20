package sportspot.catalog.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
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
    List<Facility> findAllByManagementTypeAndOwnerIsNull(String managementType);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from Facility f where f.id = :id")
    Optional<Facility> findByIdForUpdate(@Param("id") UUID id);

    @Query("""
        SELECT DISTINCT f
        FROM Facility f
        LEFT JOIN FETCH f.sports s
        WHERE f.active = true
          AND (:indoor IS NULL OR f.indoor = :indoor)
          AND (
                CAST(:sport AS string) IS NULL
                OR UPPER(s.code) = UPPER(CAST(:sport AS string))
                OR LOWER(s.name) = LOWER(CAST(:sport AS string))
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
    List<Facility> findAllByOwner_IdAndManagementType(UUID ownerId, String managementType);

    @Query("""
        SELECT DISTINCT f
        FROM Facility f
        LEFT JOIN FETCH f.sports
        WHERE f.owner.id = :ownerId
        ORDER BY f.name ASC
        """)
    List<Facility> findAllByOwnerId(@Param("ownerId") UUID ownerId);

    @Query("""
        SELECT DISTINCT f
        FROM Facility f
        LEFT JOIN FETCH f.sports
        LEFT JOIN FETCH f.owner
        WHERE f.id = :id
        """)
    Optional<Facility> findByIdWithOwnerAndSports(@Param("id") UUID id);
}
