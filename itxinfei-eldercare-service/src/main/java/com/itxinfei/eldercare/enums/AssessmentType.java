package com.itxinfei.eldercare.enums;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;

/**
 * 能力评估类型（14.5 FR-3.30.02；与字典 assessment_type 对应）。
 *
 * @author itxinfei-eldercare
 */
@Getter
@ApiModel(description = "能力评估类型")
public enum AssessmentType {

    @ApiModelProperty(value = "入院评估")
    ENTRY("1", "入院评估"),
    @ApiModelProperty(value = "出院评估")
    DISCHARGE("2", "出院评估"),
    @ApiModelProperty(value = "周期复评")
    REVIEW("3", "周期复评");

    private final String code;
    private final String name;

    AssessmentType(String code, String name) {
        this.code = code;
        this.name = name;
    }

    public static AssessmentType of(String code) {
        if (code == null) {
            return null;
        }
        for (AssessmentType type : values()) {
            if (type.code.equals(code)) {
                return type;
            }
        }
        return null;
    }
}
