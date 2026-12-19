package com.homeservice.dto.request;

import com.homeservice.entity.enums.Gender;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** 入驻申请提交请求。 */
public record StaffApplicationRequest(
        @NotBlank(message = "真实姓名不能为空")
        @Size(max = 50, message = "姓名长度不能超过 50")
        String name,

        @NotNull(message = "性别不能为空")
        Gender gender,

        @NotBlank(message = "联系电话不能为空")
        @Pattern(regexp = "^1\\d{10}$", message = "联系电话格式不正确")
        String phone,

        @NotBlank(message = "身份证号不能为空")
        @Pattern(regexp = "^\\d{17}[\\dXx]$", message = "身份证号格式不正确")
        String idCard,

        @NotBlank(message = "服务类型不能为空")
        @Size(max = 100, message = "服务类型长度不能超过 100")
        String serviceType,

        @Min(value = 0, message = "从业年限不能为负数")
        Integer yearsOfExperience,

        @Size(max = 500, message = "自我介绍长度不能超过 500")
        String intro,

        @NotBlank(message = "资质说明不能为空")
        @Size(max = 500, message = "资质说明长度不能超过 500")
        String qualifications,

        @NotBlank(message = "请上传身份证件或资质证明材料")
        @Size(max = 1000, message = "证明材料地址过长")
        String credentialFiles,

        LocalDate credentialExpireAt
) {
}
