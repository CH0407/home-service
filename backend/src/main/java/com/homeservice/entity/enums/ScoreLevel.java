package com.homeservice.entity.enums;

/** staff_scores.level：服务人员排名等级，阈值见 ranking_config。 */
public enum ScoreLevel {
    /** 优秀：≥ 优秀阈值。 */
    EXCELLENT("优秀"),
    /** 良好：≥ 良好阈值。 */
    GOOD("良好"),
    /** 合格：≥ 合格阈值。 */
    PASS("合格"),
    /** 新手：低于合格阈值。 */
    IMPROVING("新手");

    private final String label;

    ScoreLevel(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
