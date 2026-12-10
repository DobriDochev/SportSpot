package sportspot.reports.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sportspot.reports.entity.DataReport;
import sportspot.reports.entity.ReportStatus;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DataReportRepository extends JpaRepository<DataReport, UUID> {

    @Query("""
            SELECT DISTINCT r
            FROM DataReport r
            JOIN FETCH r.facility f
            JOIN FETCH r.reporter rep
            LEFT JOIN FETCH r.reviewedBy rev
            WHERE (:status IS NULL OR r.status = :status)
            ORDER BY r.createdAt DESC
            """)
    List<DataReport> findAllWithDetailsByStatus(@Param("status") ReportStatus status);

    @Query("""
            SELECT DISTINCT r
            FROM DataReport r
            JOIN FETCH r.facility f
            JOIN FETCH r.reporter rep
            LEFT JOIN FETCH r.reviewedBy rev
            WHERE r.id = :id
            """)
    Optional<DataReport> findByIdWithDetails(@Param("id") UUID id);
}
