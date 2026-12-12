package com.itxinfei.eldercare.enums;

import lombok.Getter;

import java.util.Arrays;

/**
 * 护理等级枚举（评估分 → 护理等级）。
 * <p>
 * 与前端入住评估量表（50分制，10个维度每个1-5分）保持一致，
 * 等级区间参考项目既有评估规则：
 * 总分 10 为能力完好，11-20 轻度，21-30 中度，31-40 中重度，41-50 重度。
 * 等级名称与 nursing_level 种子数据（能力完好/轻度失能/中度失能/中重度失能/重度失能）一一对应。
 * </p>
 *
 * @author itxinfei-eldercare
 */
@Getter
public enum CareGrade {

    /**
     * 能力完好
     */
    ABLE("能力完好", 0, 10),

    /**
     * 轻度失能
     */
    MILD("轻度失能", 11, 20),

    /**
     * 中度失能
     */
    MODERATE("中度失能", 21, 30),

    /**
     * 中重度失能
     */
    MODERATE_SEVERE("中重度失能", 31, 40),

    /**
     * 重度失能
     */
    SEVERE("重度失能", 41, 50);

    /**
     * 等级名称（与 nursing_level.name 对应）
     */
    private final String name;

    /**
     * 评估总分下限（含）
     */
    private final int minScore;

    /**
     * 评估总分上限（含）
     */
    private final int maxScore;

    CareGrade(String name, int minScore, int maxScore) {
        this.name = name;
        this.minScore = minScore;
        this.maxScore = maxScore;
    }

    /**
     * 根据评估总分解析护理等级。
     *
     * @param totalScore 评估总分（0-50）
     * @return 对应的护理等级，超出范围时按边界截断后匹配
     */
    public static CareGrade ofTotal(int totalScore) {
        int score = Math.max(0, Math.min(50, totalScore));
        return Arrays.stream(values())
                .filter(g -> score >= g.minScore && score <= g.maxScore)
                .findFirst()
                .orElse(SEVERE);
    }

    /**
     * 根据等级名称解析护理等级（用于解析前端评估结论 lastGrade）。
     *
     * @param gradeName 等级名称，如 "中度失能"
     * @return 对应的护理等级，无法匹配时返回 null
     */
    public static CareGrade ofName(String gradeName) {
        if (gradeName == null || gradeName.trim().isEmpty()) {
            return null;
        }
        return Arrays.stream(values())
                .filter(g -> g.name.equals(gradeName.trim()))
                .findFirst()
                .orElse(null);
    }
}
