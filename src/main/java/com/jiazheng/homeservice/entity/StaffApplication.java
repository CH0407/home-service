package com.jiazheng.homeservice.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 家政人员入驻申请实体
 * 新提交的申请默认为「待审核」，由管理员审核后变更为「已通过」或「已驳回」
 */
@Getter
@Setter
@Entity
@Table(name = "staff_application")
public class StaffApplication {

    /** 主键 */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 提交申请的平台用户 */
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    /** 申请人真实姓名 */
    @NotBlank(message = "请填写真实姓名")
    @Size(max = 30, message = "姓名长度不能超过 30 个字符")
    @Column(nullable = false, length = 30)
    private String name;

    /** 性别 */
    @NotBlank(message = "请选择性别")
    @Column(nullable = false, length = 10)
    private String gender;

    /** 身份证号 */
    @NotBlank(message = "请填写身份证号")
    @Pattern(regexp = "^\\d{15}$|^\\d{17}[\\dXx]$", message = "身份证号格式不正确（应为 15 位或 18 位）")
    @Column(nullable = false, length = 18)
    private String idCard;

    /** 联系电话 */
    @NotBlank(message = "请填写联系电话")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "请输入正确的 11 位手机号")
    @Column(nullable = false, length = 20)
    private String phone;

    /** 申请的服务类型 */
    @NotBlank(message = "请选择服务类型")
    @Column(nullable = false, length = 50)
    private String serviceType;

    /** 从业年限 */
    @Min(value = 0, message = "从业年限不能小于 0")
    @Max(value = 50, message = "从业年限不能超过 50 年")
    private Integer yearsOfExperience;

    /** 相关资质证明（证书名称、编号等） */
    @NotBlank(message = "请填写相关资质证明")
    @Size(max = 500, message = "资质证明内容不能超过 500 个字符")
    @Column(nullable = false, length = 500)
    private String qualifications;

    /** 个人简介 */
    @Size(max = 500, message = "个人简介不能超过 500 个字符")
    @Column(length = 500)
    private String intro;

    /** 审核状态：待审核 / 已通过 / 已驳回 */
    @Column(nullable = false, length = 20)
    private String status = "待审核";

    /** 申请提交时间 */
    @Column(nullable = false)
    private LocalDateTime submittedAt;

    /** 审核人（管理员账号） */
    @Column(length = 20)
    private String reviewer;

    /** 审核时间 */
    private LocalDateTime reviewedAt;

    /** 审核备注 / 驳回理由 */
    @Size(max = 500, message = "审核备注不能超过 500 个字符")
    @Column(length = 500)
    private String reviewNote;
}
