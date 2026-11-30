package com.jiazheng.homeservice.service;

import com.jiazheng.homeservice.entity.Staff;
import com.jiazheng.homeservice.entity.StaffApplication;
import com.jiazheng.homeservice.entity.User;
import com.jiazheng.homeservice.repository.StaffApplicationRepository;
import com.jiazheng.homeservice.repository.StaffRepository;
import com.jiazheng.homeservice.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 家政人员入驻申请业务层：提交申请、管理员审核流转、通知与日志
 */
@Service
@Transactional
public class StaffApplicationService {

    /** 审核状态常量 */
    public static final String STATUS_PENDING = "待审核";
    public static final String STATUS_APPROVED = "已通过";
    public static final String STATUS_REJECTED = "已驳回";

    /** 审核状态列表 */
    public static final List<String> STATUSES = List.of(STATUS_PENDING, STATUS_APPROVED, STATUS_REJECTED);

    /** 服务类型选项 */
    public static final List<String> SERVICE_TYPES =
            List.of("保洁清洗", "家电维修", "母婴护理", "老人陪护", "烹饪保姆", "搬家搬运", "其他");

    /** 性别选项 */
    public static final List<String> GENDERS = List.of("女", "男");

    /** 审核对象类型（操作日志用） */
    public static final String TARGET_TYPE = "家政人员入驻申请";

    /** 每页记录数 */
    public static final int PAGE_SIZE = 10;

    private final StaffApplicationRepository applicationRepository;
    private final StaffRepository staffRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;

    public StaffApplicationService(StaffApplicationRepository applicationRepository,
                                   StaffRepository staffRepository,
                                   UserRepository userRepository,
                                   NotificationService notificationService,
                                   AuditLogService auditLogService) {
        this.applicationRepository = applicationRepository;
        this.staffRepository = staffRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
        this.auditLogService = auditLogService;
    }

    /** 用户提交入驻申请 */
    public StaffApplication submit(User sessionUser, StaffApplication application) {
        User user = userRepository.findById(sessionUser.getId())
                .orElseThrow(() -> new IllegalArgumentException("登录用户不存在，请重新登录"));

        Optional<StaffApplication> latest = applicationRepository.findFirstByUserIdOrderByIdDesc(user.getId());
        if (latest.isPresent()) {
            String status = latest.get().getStatus();
            if (STATUS_PENDING.equals(status)) {
                throw new IllegalArgumentException("您已有一条待审核的入驻申请，请等待管理员审核结果");
            }
            if (STATUS_APPROVED.equals(status)) {
                throw new IllegalArgumentException("您的入驻申请已通过审核，无需重复提交");
            }
        }

        application.setUser(user);
        application.setStatus(STATUS_PENDING);
        application.setSubmittedAt(LocalDateTime.now());
        application.setReviewer(null);
        application.setReviewedAt(null);
        application.setReviewNote(null);
        StaffApplication saved = applicationRepository.save(application);

        notificationService.send(user, "入驻申请已提交",
                "您的家政人员入驻申请已成功提交，管理员将在 1 - 2 个工作日内完成审核，审核结果将通过站内通知告知您。",
                NotificationService.TYPE_APPLY);
        return saved;
    }

    /** 管理端多条件分页查询 */
    @Transactional(readOnly = true)
    public Page<StaffApplication> search(String keyword, String status, int page) {
        String normalizedKeyword = StringUtils.hasText(keyword) ? keyword.trim() : null;
        String normalizedStatus = StringUtils.hasText(status) ? status.trim() : null;
        Pageable pageable = PageRequest.of(Math.max(page, 1) - 1, PAGE_SIZE,
                Sort.by(Sort.Direction.DESC, "id"));
        Page<StaffApplication> result = applicationRepository.search(normalizedKeyword, normalizedStatus, pageable);
        if (result.getTotalPages() > 0 && page > result.getTotalPages()) {
            result = applicationRepository.search(normalizedKeyword, normalizedStatus,
                    PageRequest.of(result.getTotalPages() - 1, PAGE_SIZE, pageable.getSort()));
        }
        return result;
    }

    /** 按 ID 查询 */
    @Transactional(readOnly = true)
    public StaffApplication findById(Long id) {
        return applicationRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("入驻申请不存在或已被删除"));
    }

    /** 用户最近一次申请 */
    @Transactional(readOnly = true)
    public Optional<StaffApplication> currentApplication(Long userId) {
        return userId == null ? Optional.empty()
                : applicationRepository.findFirstByUserIdOrderByIdDesc(userId);
    }

    /** 用户全部申请历史 */
    @Transactional(readOnly = true)
    public List<StaffApplication> history(Long userId) {
        return applicationRepository.findByUserIdOrderByIdDesc(userId);
    }

    /** 统计某状态申请数 */
    @Transactional(readOnly = true)
    public long countByStatus(String status) {
        return applicationRepository.countByStatus(status);
    }

    /** 申请总数 */
    @Transactional(readOnly = true)
    public long count() {
        return applicationRepository.count();
    }

    /**
     * 审核通过：更新申请状态、为申请人开通服务人员权限、生成人员档案、发送通知并记录日志
     */
    public StaffApplication approve(Long id, User admin, String note) {
        StaffApplication application = requirePending(id);

        application.setStatus(STATUS_APPROVED);
        application.setReviewer(admin.getUsername());
        application.setReviewedAt(LocalDateTime.now());
        application.setReviewNote(StringUtils.hasText(note) ? note.trim() : null);

        User applicant = application.getUser();
        if (!"ADMIN".equals(applicant.getRole())) {
            applicant.setRole("STAFF");
            userRepository.save(applicant);
        }

        // 审核通过后自动生成服务人员档案，使其在平台展示并可接单
        Staff staff = new Staff();
        staff.setName(application.getName());
        staff.setGender(application.getGender());
        staff.setPhone(application.getPhone());
        staff.setServiceType(application.getServiceType());
        staff.setYearsOfExperience(application.getYearsOfExperience());
        staff.setHireDate(LocalDate.now());
        staff.setStatus("在职");
        staff.setRemark("由入驻申请 #" + application.getId() + " 审核通过后自动创建");
        staffRepository.save(staff);

        String content = "恭喜！您提交的家政人员入驻申请已通过审核，已获得平台服务人员接单权限，并将在平台服务团队中展示。";
        if (application.getReviewNote() != null) {
            content += "审核备注：" + application.getReviewNote();
        }
        notificationService.send(applicant, "入驻申请审核通过", content, NotificationService.TYPE_REVIEW);

        auditLogService.record(admin, "审核通过", TARGET_TYPE, application.getId(),
                application.getName(), application.getReviewNote());
        return application;
    }

    /**
     * 驳回申请：更新状态、发送带驳回原因的通知并记录日志
     */
    public StaffApplication reject(Long id, User admin, String note) {
        if (!StringUtils.hasText(note)) {
            throw new IllegalArgumentException("驳回申请时必须填写驳回理由");
        }
        StaffApplication application = requirePending(id);

        application.setStatus(STATUS_REJECTED);
        application.setReviewer(admin.getUsername());
        application.setReviewedAt(LocalDateTime.now());
        application.setReviewNote(note.trim());

        notificationService.send(application.getUser(), "入驻申请审核驳回",
                "您的家政人员入驻申请未通过审核。驳回原因：" + application.getReviewNote()
                        + "。您可登录平台查看申请详情，补充资料后重新提交申请。",
                NotificationService.TYPE_REVIEW);

        auditLogService.record(admin, "驳回申请", TARGET_TYPE, application.getId(),
                application.getName(), application.getReviewNote());
        return application;
    }

    /** 校验申请存在且仍处于待审核状态，避免重复审核造成数据不一致 */
    private StaffApplication requirePending(Long id) {
        StaffApplication application = findById(id);
        if (!STATUS_PENDING.equals(application.getStatus())) {
            throw new IllegalArgumentException("该申请当前状态为「" + application.getStatus() + "」，不能重复审核");
        }
        return application;
    }

    /**
     * 批量审核通过：逐条复用单条审核流程（权限开通、档案生成、通知、日志），
     * 单条失败不影响其他申请，最终返回成功与失败数量。
     */
    public BatchResult batchApprove(List<Long> ids, User admin, String note) {
        int success = 0;
        int failed = 0;
        for (Long id : ids) {
            try {
                approve(id, admin, note);
                success++;
            } catch (IllegalArgumentException e) {
                failed++;
            }
        }
        return new BatchResult(success, failed);
    }

    /**
     * 批量驳回：驳回理由必填，逐条复用单条驳回流程并通知申请人。
     */
    public BatchResult batchReject(List<Long> ids, User admin, String note) {
        if (!StringUtils.hasText(note)) {
            throw new IllegalArgumentException("批量驳回申请时必须填写驳回理由");
        }
        int success = 0;
        int failed = 0;
        for (Long id : ids) {
            try {
                reject(id, admin, note);
                success++;
            } catch (IllegalArgumentException e) {
                failed++;
            }
        }
        return new BatchResult(success, failed);
    }

    /** 批量审核结果：成功与失败条数 */
    public record BatchResult(int success, int failed) {
    }
}
