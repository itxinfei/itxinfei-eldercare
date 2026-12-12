package com.itxinfei.eldercare.enums;

import com.itxinfei.eldercare.exception.BaseException;

import java.util.Arrays;

/**
 * 健康数据单独同意用途目录（FR-3.28.01 / 14.5.106 F06-1）。
 *
 * <p>用途逐项独立、不得打包默认勾选；每个用途绑定一份最小必要字段集快照。
 * 字段集为 v1.1-48 F15-REC 推荐值，待法务确认（Q-211）。
 *
 * @author itxinfei-eldercare
 */
public enum ConsentPurpose {

    /** 体征监测：设备上报体征数据 */
    VITAL_SIGNS("体征监测", "[\"data_value\",\"alarm_time\",\"function_name\"]", "v1.0"),

    /** 健康周报：按周聚合结果（不含逐条原始值） */
    HEALTH_WEEKLY("健康周报", "[\"week_summary\"]", "v1.0"),

    /** AI 健康报告：评估结论 + 必要体征摘要（规划级 FR-3.26.02 联动） */
    AI_HEALTH_REPORT("AI健康报告", "[\"assessment_result\",\"vital_summary\"]", "v1.0");

    /** 展示名 */
    private final String label;

    /** 该用途的最小必要字段集（JSON 数组串，授权时固化到 data_scope） */
    private final String defaultDataScope;

    /** 当前授权书版本（法务确认前为占位值） */
    private final String defaultVersion;

    ConsentPurpose(String label, String defaultDataScope, String defaultVersion) {
        this.label = label;
        this.defaultDataScope = defaultDataScope;
        this.defaultVersion = defaultVersion;
    }

    public String getLabel() {
        return label;
    }

    public String getDefaultDataScope() {
        return defaultDataScope;
    }

    public String getDefaultVersion() {
        return defaultVersion;
    }

    /**
     * 按编码解析用途，非法编码直接拒绝（防止越权用途写库）。
     *
     * @param code 用途编码
     * @return 用途枚举
     */
    public static ConsentPurpose of(String code) {
        return Arrays.stream(values())
                .filter(p -> p.name().equals(code))
                .findFirst()
                .orElseThrow(() -> new BaseException("用途不存在或已下线：" + code));
    }
}
