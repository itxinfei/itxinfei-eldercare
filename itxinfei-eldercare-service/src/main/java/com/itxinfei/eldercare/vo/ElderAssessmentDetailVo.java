package com.itxinfei.eldercare.vo;

import com.itxinfei.eldercare.entity.AssessmentDimension;
import com.itxinfei.eldercare.entity.AssessmentVersion;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 能力评估详情 VO（14.5 FR-3.30.01 / FR-3.30.02：主表 + 维度取值 + 版本快照）。
 *
 * @author itxinfei-eldercare
 */
@EqualsAndHashCode(callSuper = true)
@Data
@ApiModel(description = "能力评估详情")
public class ElderAssessmentDetailVo extends ElderAssessmentVo {

    @ApiModelProperty(value = "维度取值")
    private List<AssessmentDimension> dimensions;

    @ApiModelProperty(value = "版本快照（只读）")
    private List<AssessmentVersion> versions;
}
