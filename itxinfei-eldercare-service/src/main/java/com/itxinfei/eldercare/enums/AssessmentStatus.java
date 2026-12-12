package com.itxinfei.eldercare.enums;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;

/**
 * 能力评估状态（14.5 FR-3.30.02）。
 * <p>
 * 状态机：草稿 --提交--> 已提交 --确认--> 已确认 --复评--> 已复评；历史版本只读。
 *
 * @author itxinfei-eldercare
 */
@Getter
@ApiModel(description = "能力评估状态")
public enum AssessmentStatus {

    @ApiModelProperty(value = "草稿")
    DRAFT("0", "草稿"),
    @ApiModelProperty(value = "已提交")
    SUBMITTED("1", "已提交"),
    @ApiModelProperty(value = "已确认")
    CONFIRMED("2", "已确认"),
    @ApiModelProperty(value = "已复评")
    REVIEWED("3", "已复评");

    private final String code;
    private final String name;

    AssessmentStatus(String code, String name) {
        this.code = code;
        this.name = name;
    }

    public static AssessmentStatus of(String code) {
        if (code == null) {
            return null;
        }
        for (AssessmentStatus status : values()) {
            if (status.code.equals(code)) {
                return status;
            }
        }
        return null;
    }
}
