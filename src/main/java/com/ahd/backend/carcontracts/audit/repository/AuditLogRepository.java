package com.ahd.backend.carcontracts.audit.repository;

import com.ahd.backend.carcontracts.audit.model.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Repository;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
    Page<AuditLog> findAllByCompanyId(Long companyId, Pageable pageable);
    Page<AuditLog> findAllByUserId(Long userId, Pageable pageable);

    // --- archiving / cleanup (keyset pagination by id) ---
    List<AuditLog> findByTimestampGreaterThanEqualAndTimestampLessThanAndIdGreaterThanOrderByIdAsc(
            LocalDateTime from, LocalDateTime to, Long afterId, Pageable pageable);

    List<AuditLog> findByIdGreaterThanOrderByIdAsc(Long afterId, Pageable pageable);

    @Query("select min(a.timestamp) from AuditLog a where a.timestamp < :before")
    LocalDateTime findOldestTimestampBefore(@Param("before") LocalDateTime before);

}
