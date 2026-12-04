package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.common.PageResult;
import com.homeservice.common.PageSupport;
import com.homeservice.dto.request.EvaluationCreateRequest;
import com.homeservice.dto.response.EvaluationResponse;
import com.homeservice.entity.Evaluation;
import com.homeservice.entity.ServiceOrder;
import com.homeservice.entity.enums.OrderStatus;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.repository.EvaluationRepository;
import com.homeservice.repository.ServiceOrderRepository;
import com.homeservice.repository.StaffRepository;
import com.homeservice.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/** 服务评价：仅买家可对已完成订单一单一评。 */
@Service
@Profile("!standalone")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EvaluationService {

    private static final TypeReference<List<String>> IMAGE_LIST = new TypeReference<>() {
    };

    private final EvaluationRepository evaluationRepository;
    private final ServiceOrderRepository orderRepository;
    private final StaffRepository staffRepository;
    private final StaffScoreService staffScoreService;
    private final JsonMapper jsonMapper;

    @Transactional(rollbackFor = Exception.class)
    public EvaluationResponse create(AuthUser operator, Long orderId, EvaluationCreateRequest request) {
        if (operator.role() == UserRole.ADMIN || operator.role() == UserRole.SUPER_ADMIN) {
            throw new BizException(1003, "管理员不参与评价", HttpStatus.FORBIDDEN);
        }
        ServiceOrder order = orderRepository.findById(orderId)
                .orElseThrow(() -> new BizException(80001, "订单不存在", HttpStatus.NOT_FOUND));
        if (!order.getUserId().equals(operator.id())) {
            throw new BizException(80005, "无权评价该订单", HttpStatus.FORBIDDEN);
        }
        if (order.getStatus() != OrderStatus.COMPLETED) {
            throw new BizException(140002, "订单未完成，不可评价", HttpStatus.CONFLICT);
        }
        if (evaluationRepository.existsByOrderId(orderId)) {
            throw new BizException(140001, "该订单已评价", HttpStatus.CONFLICT);
        }

        Evaluation evaluation = new Evaluation();
        evaluation.setOrderId(orderId);
        evaluation.setUserId(operator.id());
        evaluation.setStaffId(order.getStaffId());
        evaluation.setRating(request.rating());
        evaluation.setContent(blankToNull(request.content()));
        evaluation.setImageUrls(writeImages(request.imageUrls()));
        evaluation.setAnonymous(Boolean.TRUE.equals(request.anonymous()));
        try {
            evaluationRepository.saveAndFlush(evaluation);
        } catch (DataIntegrityViolationException ex) {
            throw new BizException(140001, "该订单已评价", HttpStatus.CONFLICT);
        }

        if (evaluation.getStaffId() != null) {
            Double average = evaluationRepository.averageRating(evaluation.getStaffId());
            if (average != null) {
                staffRepository.updateRating(evaluation.getStaffId(),
                        BigDecimal.valueOf(average).setScale(2, RoundingMode.HALF_UP));
            }
            // 评价提交影响评分统计，触发对应服务人员评分重算。
            staffRepository.findById(evaluation.getStaffId())
                    .ifPresent(staff -> staffScoreService.recalculate(staff.getUserId(), "评价提交重算"));
        }
        return toResponse(evaluation);
    }

    public PageResult<EvaluationResponse> listByStaff(Long staffId, Integer page, Integer pageSize) {
        staffRepository.findById(staffId)
                .orElseThrow(() -> new BizException(70001, "服务人员不存在", HttpStatus.NOT_FOUND));
        return PageResult.from(
                evaluationRepository.findByStaffIdOrderByCreatedAtDesc(staffId, PageSupport.of(page, pageSize)),
                this::toResponse);
    }

    private EvaluationResponse toResponse(Evaluation evaluation) {
        return new EvaluationResponse(evaluation.getId(), evaluation.getOrderId(), evaluation.getStaffId(),
                evaluation.getRating(), evaluation.getContent(), readImages(evaluation.getImageUrls()),
                evaluation.getAnonymous(), evaluation.getCreatedAt());
    }

    private String writeImages(List<String> imageUrls) {
        if (imageUrls == null || imageUrls.isEmpty()) {
            return null;
        }
        return jsonMapper.writeValueAsString(imageUrls);
    }

    private List<String> readImages(String imageUrls) {
        if (imageUrls == null || imageUrls.isBlank()) {
            return List.of();
        }
        return jsonMapper.readValue(imageUrls, IMAGE_LIST);
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
