package com.jiazheng.homeservice.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/**
 * 服务人员实体
 */
@Getter
@Setter
@Entity
@Table(name = "staff")
public class Staff {

    /** 主键 */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 姓名 */
    @NotBlank(message = "姓名不能为空")
    @Column(nullable = false, length = 50)
    private String name;

    /** 性别 */
    @NotBlank(message = "请选择性别")
    @Column(nullable = false, length = 10)
    private String gender;

    /** 联系电话 */
    @NotBlank(message = "联系电话不能为空")
    @Column(nullable = false, length = 20)
    private String phone;

    /** 服务类型：保洁清洗 / 家电维修 / 母婴护理 / 老人陪护 / 烹饪保姆 / 搬家搬运 / 其他 */
    @NotBlank(message = "请选择服务类型")
    @Column(nullable = false, length = 50)
    private String serviceType;

    /** 从业年限 */
    private Integer yearsOfExperience;

    /** 服务评分（0 - 5）*/
    private Double rating;

    /** 入职日期 */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate hireDate;

    /** 在职状态：在职 / 离职 */
    @Column(nullable = false, length = 20)
    private String status = "在职";

    /** 备注 */
    @Column(length = 500)
    private String remark;
}