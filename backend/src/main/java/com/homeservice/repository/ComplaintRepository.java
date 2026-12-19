package com.homeservice.repository;

import com.homeservice.entity.Complaint;
import com.homeservice.entity.enums.ComplaintStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.time.LocalDateTime;

/** 投诉工单仓储。 */
public interface ComplaintRepository extends JpaRepository<Complaint, Long> {

    /** 同一订单是否存在未结（待处理 / 处理中）的投诉。 */
    boolean existsByOrderIdAndStatusIn(Long orderId, Collection<ComplaintStatus> statuses);

    Page<Complaint> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    Page<Complaint> findAllByOrderByCreatedAtDesc(Pageable pageable);

    Page<Complaint> findByStatusOrderByCreatedAtDesc(ComplaintStatus status, Pageable pageable);

    List<Complaint> findByOrderIdOrderByCreatedAtDesc(Long orderId);

    List<Complaint> findByStatusAndFirstRespondedAtIsNullAndReminderSentAtIsNullAndResponseDueAtBetween(
            ComplaintStatus status, LocalDateTime from, LocalDateTime to);

    List<Complaint> findByStatusAndFirstRespondedAtIsNullAndEscalatedAtIsNullAndResponseDueAtBefore(
            ComplaintStatus status, LocalDateTime deadline);
}
