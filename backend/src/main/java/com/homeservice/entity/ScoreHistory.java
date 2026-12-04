package com.homeservice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/** 服务人员排名得分变更历史（表 score_history），只追加。 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "score_history")
public class ScoreHistory extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private Long userId;

    /** 变更前得分，首次生成时为空。 */
    @Column(name = "old_score", precision = 5, scale = 2)
    private BigDecimal oldScore;

    @Column(name = "new_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal newScore;

    @Column(name = "reason", nullable = false, length = 255)
    private String reason;
}
