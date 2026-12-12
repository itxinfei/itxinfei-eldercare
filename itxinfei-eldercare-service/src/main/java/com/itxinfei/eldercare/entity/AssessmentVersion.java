package com.itxinfei.eldercare.entity;

import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 能力评估版本快照（14.5 FR-3.30.02）。
 * <p>
 * 提交时点写入全量 JSON 快照，仅追加：不提供修改与删除接口。
 *
 * @author itxinfei-eldercare
 */
@EqualsAndHashCode(callSuper = true)
@Data
@ApiModel(description = "能力评估版本快照")
public class AssessmentVersion extends BaseEntity {

    @ApiModelProperty(value = "评估主表ID")
    private Long assessmentId;

    @ApiModelProperty(value = "版本号")
    private Integer versionNo;

    @ApiModelProperty(value = "提交时点全量快照（JSON）")
    private String snapshot;

    @ApiModelProperty(value = "操作人ID")
    private Long operatorId;

    @ApiModelProperty(value = "操作人姓名")
    private String operatorName;
}
