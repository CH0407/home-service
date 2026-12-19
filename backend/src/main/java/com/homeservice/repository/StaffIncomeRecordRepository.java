package com.homeservice.repository;

import com.homeservice.entity.StaffIncomeRecord;
import com.homeservice.entity.enums.IncomeStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import java.util.Optional;

/** 服务人员收入仓储。 */
public interface StaffIncomeRecordRepository extends JpaRepository<StaffIncomeRecord, Long> {

    boolean existsByOrderId(Long orderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from StaffIncomeRecord r where r.id = :id")
    Optional<StaffIncomeRecord> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            select r from StaffIncomeRecord r
            where (:staffId is null or r.staffId = :staffId)
              and (:status is null or r.status = :status)
            order by r.settleDate desc, r.id desc
            """)
    Page<StaffIncomeRecord> search(@Param("staffId") Long staffId,
                                   @Param("status") IncomeStatus status,
                                   Pageable pageable);

    @Query("""
            select coalesce(sum(r.netAmountFen), 0) from StaffIncomeRecord r
            where r.staffId = :staffId and r.settleDate = :settleDate
            """)
    Long sumNetByStaffAndDate(@Param("staffId") Long staffId, @Param("settleDate") LocalDate settleDate);

    /** 按人员 / 结算日 / 状态汇总金额与条数，用于管理端财务口径。 */
    @Query("""
            select coalesce(sum(r.grossAmountFen), 0), coalesce(sum(r.commissionFen), 0),
                   coalesce(sum(r.netAmountFen), 0), count(r)
            from StaffIncomeRecord r
            where (:staffId is null or r.staffId = :staffId)
              and (:settleDate is null or r.settleDate = :settleDate)
              and (:status is null or r.status = :status)
            """)
    Object[] summarize(@Param("staffId") Long staffId,
                       @Param("settleDate") LocalDate settleDate,
                       @Param("status") IncomeStatus status);
}
