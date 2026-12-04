package com.homeservice.entity;

import com.homeservice.entity.enums.ScoreLevel;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;

/** 服务人员当前排名得分（表 staff_scores），一个账号最多一份。 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "staff_scores")
public class StaffScore extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private Long userId;

    /** 综合得分 0.00-100.00。 */
    @Column(name = "score", nullable = false, precision = 5, scale = 2)
    private BigDecimal score = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "level", nullable = false, length = 20)
    private ScoreLevel level = ScoreLevel.IMPROVING;

    /** 分项明细（Q/R/A/P 等）JSON 字符串。 */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "detail_json", columnDefinition = "json")
    private String detailJson;

    /** 是否冻结：冻结后不参与排名展示。 */
    @Column(name = "frozen", nullable = false)
    private Boolean frozen = Boolean.FALSE;
}
