package com.homeservice.repository;

import com.homeservice.entity.ServiceOrder;
import com.homeservice.entity.enums.OperatorType;
import com.homeservice.entity.enums.OrderStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** 订单仓储。 */
public interface ServiceOrderRepository extends JpaRepository<ServiceOrder, Long> {

    boolean existsByOrderNo(String orderNo);

    boolean existsByAddressId(Long addressId);

    boolean existsByAddressIdAndStatusIn(Long addressId, Collection<OrderStatus> statuses);

    /** 解除历史订单对地址簿的引用，保留订单上的地址快照。 */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update ServiceOrder o set o.addressId = null where o.addressId = :addressId")
    int detachAddress(@Param("addressId") Long addressId);

    boolean existsByItemId(Long itemId);

    boolean existsByStaffId(Long staffId);

    boolean existsByStaffIdAndStatusIn(Long staffId, Collection<OrderStatus> statuses);

    boolean existsByStaffIdAndStatusInAndIdNot(Long staffId, Collection<OrderStatus> statuses, Long id);

    long countByStaffIdAndStatusAndCancelledBy(Long staffId, OrderStatus status,
                                               OperatorType cancelledBy);

    boolean existsByUserIdAndItemIdAndStatusIn(Long userId, Long itemId, Collection<OrderStatus> statuses);

    List<ServiceOrder> findByStatusAndCreatedAtBefore(OrderStatus status, LocalDateTime createdAt, Pageable pageable);

    /** 状态变更前锁定订单行，避免先读后锁导致乐观锁覆盖。 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from ServiceOrder o where o.id = :id")
    Optional<ServiceOrder> findByIdForUpdate(@Param("id") Long id);

    List<ServiceOrder> findByUserIdAndStatusIn(Long userId, Collection<OrderStatus> statuses);

    /** 某服务人员在指定开始时间范围内的有效订单，用于可约时段占用计算。 */
    List<ServiceOrder> findByStaffIdAndStatusInAndServiceStartAtBetween(Long staffId,
                                                                       Collection<OrderStatus> statuses,
                                                                       LocalDateTime from,
                                                                       LocalDateTime to);

    /** 指定完成日期区间内的订单，用于 T+1 结算。 */
    List<ServiceOrder> findByStatusAndCompletedAtGreaterThanEqualAndCompletedAtBefore(
            OrderStatus status, LocalDateTime from, LocalDateTime to);

    /** 冻结期已满的完成订单，按完成时间顺序生成正式结算。 */
    List<ServiceOrder> findByStatusAndCompletedAtBeforeOrderByCompletedAtAscIdAsc(
            OrderStatus status, LocalDateTime completedBefore);

    List<ServiceOrder> findByStatusAndAcceptedAtBefore(OrderStatus status, LocalDateTime acceptedBefore);

    List<ServiceOrder> findByStatusAndOfferExpiresAtBefore(OrderStatus status, LocalDateTime expiredBefore);

    List<ServiceOrder> findByStatusAndCompletionSubmittedAtBefore(
            OrderStatus status, LocalDateTime submittedBefore);

    long countByUserIdAndStatusIn(Long userId, Collection<OrderStatus> statuses);

    /** 工作台：仅返回当前用户自己的最近订单。 */
    List<ServiceOrder> findTop3ByUserIdOrderByCreatedAtDesc(Long userId);

    /** 工作台：当前用户自己的订单总数。 */
    long countByUserId(Long userId);

    /** 工作台：当前用户自己的已完成订单金额合计（分）。 */
    @Query("""
            select coalesce(sum(o.totalAmountFen), 0) from ServiceOrder o
            where o.userId = :userId and o.status = :status
            """)
    Long sumAmountByUserIdAndStatus(@Param("userId") Long userId, @Param("status") OrderStatus status);

    /** 某服务人员的已完成订单，按完成时间升序，用于「同一客户最早 3 单」防刷统计。 */
    List<ServiceOrder> findByStaffIdAndStatusOrderByCompletedAtAscIdAsc(Long staffId, OrderStatus status);

    long countByStaffIdAndStatus(Long staffId, OrderStatus status);

    boolean existsByStaffIdAndStatusAndIdNot(Long staffId, OrderStatus status, Long id);

    boolean existsByStaffIdAndStatus(Long staffId, OrderStatus status);

    /** 超时取消：仅当订单仍为待确认时原子更新，保证多实例下只取消一次。 */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update ServiceOrder o
               set o.status = :toStatus,
                   o.cancelledAt = :now,
                   o.cancelledBy = :operatorType,
                   o.cancelReason = :reason
             where o.id = :id
               and o.status = :fromStatus
            """)
    int cancelIfPending(@Param("id") Long id,
                        @Param("toStatus") OrderStatus toStatus,
                        @Param("fromStatus") OrderStatus fromStatus,
                        @Param("now") LocalDateTime now,
                        @Param("operatorType") OperatorType operatorType,
                        @Param("reason") String reason);

    Optional<ServiceOrder> findByIdAndUserId(Long id, Long userId);

    List<ServiceOrder> findTop3ByOrderByCreatedAtDesc();

    @Query("""
            select o from ServiceOrder o
            where o.userId = :userId
              and (:status is null or o.status = :status)
              and (:keyword is null
                   or lower(o.orderNo) like lower(concat('%', :keyword, '%'))
                   or lower(o.contactName) like lower(concat('%', :keyword, '%')))
            order by o.createdAt desc
            """)
    Page<ServiceOrder> searchByUser(@Param("userId") Long userId,
                                    @Param("status") OrderStatus status,
                                    @Param("keyword") String keyword,
                                    Pageable pageable);

    /** 服务人员视角：仅返回指派给本人的订单。 */
    @Query("""
            select o from ServiceOrder o
            where o.staffId = :staffId
              and (:status is null or o.status = :status)
              and (:keyword is null
                   or lower(o.orderNo) like lower(concat('%', :keyword, '%'))
                   or lower(o.contactName) like lower(concat('%', :keyword, '%')))
            order by o.createdAt desc
            """)
    Page<ServiceOrder> searchByStaff(@Param("staffId") Long staffId,
                                     @Param("status") OrderStatus status,
                                     @Param("keyword") String keyword,
                                     Pageable pageable);

    /** 同一项目、同一时间片内的待确认订单。 */
    @Query("""
            select o from ServiceOrder o
            where o.itemId = :itemId and o.status = :status
              and o.serviceStartAt >= :start and o.serviceStartAt < :end
            """)
    List<ServiceOrder> findCompetingByItem(@Param("itemId") Long itemId,
                                           @Param("status") OrderStatus status,
                                           @Param("start") LocalDateTime start,
                                           @Param("end") LocalDateTime end);

    /** 同一服务人员、同一时间片内的待确认订单。 */
    @Query("""
            select o from ServiceOrder o
            where o.staffId = :staffId and o.status = :status
              and o.serviceStartAt >= :start and o.serviceStartAt < :end
            """)
    List<ServiceOrder> findCompetingByStaff(@Param("staffId") Long staffId,
                                            @Param("status") OrderStatus status,
                                            @Param("start") LocalDateTime start,
                                            @Param("end") LocalDateTime end);

    @Query("""
            select o from ServiceOrder o
            where (:status is null or o.status = :status)
              and (:keyword is null
                   or lower(o.orderNo) like lower(concat('%', :keyword, '%'))
                   or lower(o.contactName) like lower(concat('%', :keyword, '%')))
              and (:start is null or o.createdAt >= :start)
              and (:end is null or o.createdAt < :end)
            order by o.createdAt desc
            """)
    Page<ServiceOrder> searchAll(@Param("status") OrderStatus status,
                                 @Param("keyword") String keyword,
                                 @Param("start") LocalDateTime start,
                                 @Param("end") LocalDateTime end,
                                 Pageable pageable);

    @Query("""
            select o.status as status, count(o) as total
            from ServiceOrder o
            group by o.status
            """)
    List<StatusCount> countGroupByStatus();

    @Query("select coalesce(sum(o.totalAmountFen), 0) from ServiceOrder o where o.status = :status")
    Long sumAmountByStatus(@Param("status") OrderStatus status);

    @Query("select coalesce(sum(o.refundedFen), 0) from ServiceOrder o where o.status = :status")
    Long sumRefundedByStatus(@Param("status") OrderStatus status);

    @Query("""
            select coalesce(sum(o.refundedFen), 0) from ServiceOrder o
            where o.userId = :userId and o.status = :status
            """)
    Long sumRefundedByUserAndStatus(@Param("userId") Long userId, @Param("status") OrderStatus status);

    @Query("""
            select coalesce(sum(o.totalAmountFen), 0) from ServiceOrder o
            where o.status = :status
              and o.completedAt >= :start and o.completedAt < :end
            """)
    Long sumAmountBetween(@Param("status") OrderStatus status,
                          @Param("start") LocalDateTime start,
                          @Param("end") LocalDateTime end);

    @Query("""
            select coalesce(sum(o.refundedFen), 0) from ServiceOrder o
            where o.status = :status
              and o.completedAt >= :start and o.completedAt < :end
            """)
    Long sumRefundedBetween(@Param("status") OrderStatus status,
                            @Param("start") LocalDateTime start,
                            @Param("end") LocalDateTime end);

    long countByStatus(OrderStatus status);

    /** 状态分布聚合投影。 */
    interface StatusCount {
        OrderStatus getStatus();

        long getTotal();
    }
}
