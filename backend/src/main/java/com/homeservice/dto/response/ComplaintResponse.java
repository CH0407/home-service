package com.homeservice.dto.response;

import com.homeservice.entity.Complaint;
import com.homeservice.entity.enums.CompensationType;
import com.homeservice.entity.enums.ComplaintStatus;
import com.homeservice.entity.enums.ComplaintType;

import java.time.LocalDateTime;
import java.util.List;

/** 投诉工单响应；orderNo / staffName 为展示用快照。 */
public record ComplaintResponse(
        Long id,
        Long orderId,
        String orderNo,
        Long userId,
        Long staffId,
        String staffName,
        ComplaintType type,
        String description,
        List<String> images,
        ComplaintStatus status,
        String solution,
        CompensationType compensationType,
        Long compensationAmountFen,
        Long handlerId,
        Long assigneeId,
        LocalDateTime responseDueAt,
        LocalDateTime firstRespondedAt,
        boolean responseOverdue,
        LocalDateTime handledAt,
        LocalDateTime createdAt
) {

    public static ComplaintResponse from(Complaint complaint, String orderNo, String staffName,
                                         List<String> images) {
        return new ComplaintResponse(complaint.getId(), complaint.getOrderId(), orderNo, complaint.getUserId(),
                complaint.getStaffId(), staffName, complaint.getType(), complaint.getDescription(), images,
                complaint.getStatus(), complaint.getSolution(), complaint.getCompensationType(),
                complaint.getCompensationAmountFen(), complaint.getHandlerId(), complaint.getAssigneeId(),
                complaint.getResponseDueAt(), complaint.getFirstRespondedAt(),
                complaint.getFirstRespondedAt() == null
                        && complaint.getResponseDueAt() != null
                        && complaint.getResponseDueAt().isBefore(LocalDateTime.now()),
                complaint.getHandledAt(), complaint.getCreatedAt());
    }
}
