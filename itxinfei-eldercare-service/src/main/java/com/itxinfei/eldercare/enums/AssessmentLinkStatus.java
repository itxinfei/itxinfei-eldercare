package com.itxinfei.eldercare.enums;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;

/**
 * 评估结论联动状态（14.5 FR-3.30.03 F07-1）。
 * <p>
 * 状态机：待联动 --生成建议--> 已建议 --确认--> 已确认 --标记告知--> 已告知。
 * 状态位仅表示联动链进度，不落既有护理计划表；「已告知」只置位不真发消息。
 *
 * @author itxinfei-eldercare
 */
@Getter
@ApiModel(description = "评估结论联动状态")
public enum AssessmentLinkStatus {

    @ApiModelProperty(value = "待联动")
    PENDING("0", "待联动"),
    @ApiModelProperty(value = "已建议")
    SUGGESTED("1", "已建议"),
    @ApiModelProperty(value = "已确认")
    CONFIRMED("2", "已确认"),
    @ApiModelProperty(value = "已告知")
    NOTIFIED("3", "已告知");

    private final String code;
    private final String name;

    AssessmentLinkStatus(String code, String name) {
        this.code = code;
        this.name = name;
    }

    public static AssessmentLinkStatus of(String code) {
        if (code == null) {
            return null;
        }
        for (AssessmentLinkStatus status : values()) {
            if (status.code.equals(code)) {
                return status;
            }
        }
        return null;
    }
}
