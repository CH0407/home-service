package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.common.PageResult;
import com.homeservice.common.PageSupport;
import com.homeservice.dto.request.StaffApplicationRequest;
import com.homeservice.dto.response.BatchResultResponse;
import com.homeservice.dto.response.MyApplicationResponse;
import com.homeservice.dto.response.StaffApplicationResponse;
import com.homeservice.entity.Staff;
import com.homeservice.entity.StaffApplication;
import com.homeservice.entity.SysUser;
import com.homeservice.entity.enums.ApplicationStatus;
import com.homeservice.entity.enums.NotificationRelatedType;
import com.homeservice.entity.enums.NotificationType;
import com.homeservice.entity.enums.StaffStatus;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.repository.StaffApplicationRepository;
import com.homeservice.repository.StaffRepository;
import com.homeservice.repository.SysUserRepository;
import com.homeservice.security.AuthUser;
import com.homeservice.security.IdCardCrypto;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** 入驻申请与审核。 */
@Service
@Profile("!standalone")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StaffApplicationService {

    private final StaffApplicationRepository applicationRepository;
    private final SysUserRepository userRepository;
    private final StaffRepository staffRepository;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;
    private final PrivateDocumentService privateDocumentService;
    private final StaffQualificationService qualificationService;
    private final IdCardCrypto idCardCrypto;

    @Transactional
    public StaffApplicationResponse submit(Long userId, StaffApplicationRequest request) {
        // 仅拦截重复的待审核申请；已通过的存量服务人员可重新提交申请用于资质续期/复核
        if (applicationRepository.existsByUserIdAndStatusIn(userId,
                List.of(ApplicationStatus.PENDING))) {
            throw new BizException(90003, "已有待审核的申请", HttpStatus.CONFLICT);
        }
        privateDocumentService.validateOwnedDocuments(userId, request.credentialFiles());
        StaffApplication application = new StaffApplication();
        application.setUserId(userId);
        application.setName(request.name().trim());
        application.setGender(request.gender());
        application.setPhone(request.phone().trim());
        application.setIdCard(idCardCrypto.encrypt(request.idCard().trim()));
        application.setServiceType(request.serviceType().trim());
        application.setYearsOfExperience(request.yearsOfExperience());
        application.setIntro(request.intro());
        application.setQualifications(request.qualifications().trim());
        application.setCredentialFiles(request.credentialFiles());
        application.setCredentialExpireAt(request.credentialExpireAt());
        application.setStatus(ApplicationStatus.PENDING);
        application.setSubmittedAt(LocalDateTime.now());
        return toResponse(applicationRepository.save(application));
    }

    public MyApplicationResponse mine(Long userId) {
        List<StaffApplicationResponse> history = applicationRepository
                .findByUserIdOrderBySubmittedAtDescIdDesc(userId).stream()
                .map(this::toResponse)
                .toList();
        return new MyApplicationResponse(history.isEmpty() ? null : history.get(0), history);
    }

    public PageResult<StaffApplicationResponse> listAdmin(ApplicationStatus status, String serviceType,
                                                          String keyword, Integer page, Integer pageSize) {
        return PageResult.from(
                applicationRepository.search(status, blankToNull(serviceType), blankToNull(keyword),
                        PageSupport.of(page, pageSize, Sort.by(Sort.Direction.DESC, "submittedAt"))),
                this::toResponse);
    }

    public StaffApplicationResponse detail(Long id) {
        return toResponse(find(id));
    }

    @Transactional
    public StaffApplicationResponse approve(AuthUser operator, Long id, String note) {
        StaffApplication application = find(id);
        approveInternal(operator, application, note);
        return toResponse(application);
    }

    @Transactional
    public StaffApplicationResponse reject(AuthUser operator, Long id, String note) {
        String trimmed = requireNote(note);
        StaffApplication application = find(id);
        rejectInternal(operator, application, trimmed);
        return toResponse(application);
    }

    @Transactional
    public BatchResultResponse batchApprove(AuthUser operator, List<Long> ids, String note) {
        int success = 0;
        int failed = 0;
        for (Long id : ids.stream().distinct().toList()) {
            StaffApplication application = applicationRepository.findById(id).orElse(null);
            if (application == null || application.getStatus() != ApplicationStatus.PENDING) {
                failed++;
                continue;
            }
            try {
                approveInternal(operator, application, note);
                success++;
            } catch (BizException ex) {
                failed++;
            }
        }
        return new BatchResultResponse(success, failed);
    }

    @Transactional
    public BatchResultResponse batchReject(AuthUser operator, List<Long> ids, String note) {
        String trimmed = requireNote(note);
        int success = 0;
        int failed = 0;
        for (Long id : ids.stream().distinct().toList()) {
            StaffApplication application = applicationRepository.findById(id).orElse(null);
            if (application == null || application.getStatus() != ApplicationStatus.PENDING) {
                failed++;
                continue;
            }
            try {
                rejectInternal(operator, application, trimmed);
                success++;
            } catch (BizException ex) {
                failed++;
            }
        }
        return new BatchResultResponse(success, failed);
    }

    // ------------------------------------------------------------------
    // 内部方法
    // ------------------------------------------------------------------

    private StaffApplicationResponse toResponse(StaffApplication application) {
        return StaffApplicationResponse.from(application, idCardCrypto.decrypt(application.getIdCard()));
    }

    private void approveInternal(AuthUser operator, StaffApplication application, String note) {
        if (application.getStatus() != ApplicationStatus.PENDING) {
            throw new BizException(90002, "申请状态不允许审核", HttpStatus.CONFLICT);
        }
        if (application.getCredentialExpireAt() != null
                && application.getCredentialExpireAt().isBefore(LocalDate.now())) {
            throw new BizException(90002, "资质材料已过期，不能通过审核", HttpStatus.CONFLICT);
        }
        // 审核前校验服务类型能匹配到至少一个服务分类，避免通过后无法发布项目或接单
        if (qualificationService.countMatchedCategories(application.getServiceType()) == 0) {
            throw new BizException(90002, "服务类型未匹配到任何服务分类，请先调整申请的服务类型或配置对应分类",
                    HttpStatus.CONFLICT);
        }

        application.setStatus(ApplicationStatus.APPROVED);
        application.setReviewerId(operator.id());
        application.setReviewedAt(LocalDateTime.now());
        application.setReviewNote(note);
        applicationRepository.save(application);

        Staff existing = staffRepository.findByUserId(application.getUserId()).orElse(null);
        boolean renewal = existing != null;
        Staff staff = renewal ? existing : new Staff();
        staff.setUserId(application.getUserId());
        staff.setName(application.getName());
        staff.setGender(application.getGender());
        staff.setPhone(application.getPhone());
        staff.setServiceType(application.getServiceType());
        staff.setYearsOfExperience(application.getYearsOfExperience());
        staff.setIntro(application.getIntro());
        if (renewal) {
            // 资质续期/复核通过：解除到期停单，更新分类资质有效期
            staff.setBlockedFlag(Boolean.FALSE);
            staff.setBlockedReason(null);
            if (staff.getStatus() == StaffStatus.PENDING_REVIEW || staff.getStatus() == StaffStatus.REJECTED) {
                staff.setStatus(StaffStatus.IDLE);
            }
        } else {
            staff.setStatus(StaffStatus.IDLE);
            staff.setBlockedFlag(Boolean.FALSE);
            staff.setServedCount(0);
            staff.setHireDate(LocalDate.now());
        }
        staff = staffRepository.save(staff);
        qualificationService.bindFromApplication(
                staff, application.getServiceType(), application.getCredentialExpireAt());

        userRepository.findById(application.getUserId()).ifPresent(user -> upgradeToStaff(user));

        notificationService.send(application.getUserId(),
                renewal ? "资质更新审核通过" : "入驻申请审核通过",
                renewal ? "你的资质更新申请已通过审核，接单资格与分类资质有效期已恢复。"
                        : "恭喜！你的入驻申请已通过审核，现已获得接单能力。",
                NotificationType.AUDIT, NotificationRelatedType.APPLICATION, application.getId());
        auditLogService.record(operator, "STAFF", "AUDIT", "STAFF_APPLICATION", application.getId(),
                renewal ? "资质续期审核通过" : "审核通过");
    }

    private void rejectInternal(AuthUser operator, StaffApplication application, String note) {
        if (application.getStatus() != ApplicationStatus.PENDING) {
            throw new BizException(90002, "申请状态不允许审核", HttpStatus.CONFLICT);
        }
        application.setStatus(ApplicationStatus.REJECTED);
        application.setReviewerId(operator.id());
        application.setReviewedAt(LocalDateTime.now());
        application.setReviewNote(note);
        applicationRepository.save(application);

        notificationService.send(application.getUserId(), "入驻申请未通过",
                "你的入驻申请未通过审核：" + note, NotificationType.AUDIT,
                NotificationRelatedType.APPLICATION, application.getId());
        auditLogService.record(operator, "STAFF", "AUDIT", "STAFF_APPLICATION", application.getId(),
                "审核驳回：" + note);
    }

    private void upgradeToStaff(SysUser user) {
        if (user.getRole() == UserRole.USER) {
            user.setRole(UserRole.STAFF);
            userRepository.save(user);
        }
    }

    private StaffApplication find(Long id) {
        return applicationRepository.findById(id)
                .orElseThrow(() -> new BizException(90001, "入驻申请不存在", HttpStatus.NOT_FOUND));
    }

    private String requireNote(String note) {
        String trimmed = note == null ? null : note.trim();
        if (trimmed == null || trimmed.isEmpty()) {
            throw new BizException(10001, "驳回理由不能为空");
        }
        return trimmed;
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
