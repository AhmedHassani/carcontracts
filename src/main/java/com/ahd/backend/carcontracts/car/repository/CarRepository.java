package com.ahd.backend.carcontracts.car.repository;

import com.ahd.backend.carcontracts.car.dto.CarSearchCriteria;
import com.ahd.backend.carcontracts.car.model.Car;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CarRepository extends JpaRepository<Car, Long>, JpaSpecificationExecutor<Car> {
    Optional<Car> findByIdAndCompanyIdAndDeletedFalse(Long id , Long CompanyId);
    //Optional<Car> findById(Long id);
    boolean existsByChassisNumberAndCompanyIdAndStatus(String chassisNumber , Long compnayId , String status);
    boolean existsByCompanyId(Long companyId);
    boolean existsByPlateNumberAndWalletNumberAndTypeOfCarPlateAndCompanyIdAndStatus(String plateNumber , String walletNumber , String typeOfCarPlate , Long compnayId , String status);
    @EntityGraph(attributePaths = "attachments")
    Optional<Car> findWithAttachmentsByIdAndCompanyId(Long id , Long CompanyId);
    @Query("""
            SELECT COUNT(c)
            FROM Car c
            WHERE c.companyId = :companyId
              AND c.status = :status
              AND c.createdAt BETWEEN :start AND :end
            """)
    Long countByCompanyIdAndCreatedAtBetween(@Param("companyId") Long companyId,
                                             @Param("status") String status,
                                             @Param("start") LocalDateTime start,
                                             @Param("end") LocalDateTime end);
    // this issue happen because the paid date
    @Query("""
            SELECT COUNT(c)
            FROM Car c
            WHERE c.companyId = :companyId
              AND (c.status = :status OR c.status = :status2)
              AND c.paidAt BETWEEN :start AND :end
            """)
    Long countByCompanyIdAndStatusAndCreatedAtBetween(@Param("companyId") Long companyId,
                                                      @Param("status") String status,
                                                      @Param("status2") String status2,
                                                      @Param("start") LocalDateTime start,
                                                      @Param("end") LocalDateTime end);


 @Query("""
    SELECT SUM(CAST(c.carPrice AS long))
    FROM Car c
    WHERE c.companyId = :companyId
      AND c.status != 'Pending'
      AND c.paidAt BETWEEN :start AND :end
    """)
Long sumCarPriceByCompanyIdAndCreatedAtBetween(@Param("companyId") Long companyId,
                                               @Param("start") LocalDateTime start,
                                               @Param("end") LocalDateTime end);

 /** Same as sumCarPriceByCompanyIdAndCreatedAtBetween, grouped by paid day in one query (was one query per day). */
 @Query("""
    SELECT CAST(c.paidAt AS LocalDate), SUM(CAST(c.carPrice AS long))
    FROM Car c
    WHERE c.companyId = :companyId
      AND c.status != 'Pending'
      AND c.paidAt >= :start AND c.paidAt < :end
    GROUP BY CAST(c.paidAt AS LocalDate)
    """)
 List<Object[]> sumCarPriceByPaidDay(@Param("companyId") Long companyId,
                                     @Param("start") LocalDateTime start,
                                     @Param("end") LocalDateTime end);

List<Car> findByDeletedFalse();

 @Query("SELECT c FROM Car c WHERE c.deleted = false " +
           "AND c.annualContractDate IS NOT NULL " +
           "AND c.annualContractDate <= :endDate")
    List<Car> findCarsWithAnnualContractExpiringBefore(@Param("endDate") LocalDate endDate);

    // Get cars with expired annual contracts
    @Query("SELECT c FROM Car c WHERE c.deleted = false " +
           "AND c.annualContractDate IS NOT NULL " +
           "AND c.annualContractDate < :today")
    List<Car> findCarsWithExpiredAnnualContract(@Param("today") LocalDate today);
    
    // Get cars with expiring inspections
    @Query("SELECT c FROM Car c WHERE c.deleted = false " +
           "AND c.inspectionDate IS NOT NULL " +
           "AND c.inspectionDate <= :endDate")
    List<Car> findCarsWithInspectionExpiringBefore(@Param("endDate") LocalDate endDate);
    
    // Get cars with expired inspections
    @Query("SELECT c FROM Car c WHERE c.deleted = false " +
           "AND c.inspectionDate IS NOT NULL " +
           "AND c.inspectionDate < :today")
    List<Car> findCarsWithExpiredInspection(@Param("today") LocalDate today);
    
    // Get cars by company with expiring dates
    @Query("SELECT c FROM Car c WHERE c.deleted = false " +
           "AND c.companyId = :companyId " +
           "AND c.annualContractDate BETWEEN :startDate AND :endDate")
    List<Car> findCarsByCompanyWithAnnualContractExpiring(@Param("companyId") Long companyId,
                                                          @Param("startDate") LocalDate startDate,
                                                          @Param("endDate") LocalDate endDate);


}
