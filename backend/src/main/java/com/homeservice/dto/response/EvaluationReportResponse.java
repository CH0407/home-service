package com.homeservice.dto.response;

import com.homeservice.entity.Evaluation;
import com.homeservice.entity.EvaluationReport;
import com.homeservice.entity.Staff;
import com.homeservice.entity.enums.ReportStatus;

import java.time.LocalDateTime;

/** 评价举报响应。 */
public record EvaluationReportResponse(
        Long id,
        Long evaluationId,
        Long orderId,
        Long staffId,
        String staffName,
        Integer evaluationRating,
        String evaluationContent,
        Long reporterUserId,
        String reason,
        ReportStatus status,
        String handleNote,
        LocalDateTime handledAt,
        LocalDateTime createdAt
) {

    public static EvaluationReportResponse of(EvaluationReport report, Staff staff, Evaluation evaluation) {
        return new EvaluationReportResponse(
                report.getId(),
                report.getEvaluationId(),
                report.getOrderId(),
                report.getStaffId(),
                staff == null ? null : staff.getName(),
                evaluation == null ? null : evaluation.getRating(),
                evaluation == null ? null : evaluation.getContent(),
                report.getReporterUserId(),
                report.getReason(),
                report.getStatus(),
                report.getHandleNote(),
                report.getHandledAt(),
                report.getCreatedAt());
    }
}
