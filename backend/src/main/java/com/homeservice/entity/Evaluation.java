package com.homeservice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 服务评价（表 evaluation）：一单一评。 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "evaluation")
public class Evaluation extends BaseEntity {

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "staff_id")
    private Long staffId;

    /** 评分 1-5。 */
    @JdbcTypeCode(SqlTypes.TINYINT)
    @Column(name = "rating", nullable = false)
    private Integer rating;

    @Column(name = "content", length = 500)
    private String content;

    /** 图片 URL 列表，JSON 数组字符串。 */
    @JdbcTypeCode(SqlTypes.LONGVARCHAR)
    @Column(name = "image_urls", columnDefinition = "text")
    private String imageUrls;

    @Column(name = "is_anonymous", nullable = false)
    private Boolean anonymous = Boolean.FALSE;
}
