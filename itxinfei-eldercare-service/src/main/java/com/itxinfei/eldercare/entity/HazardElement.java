package com.itxinfei.eldercare.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 重大事故隐患要素库实体（14.5.124 / FR-3.30.07）。
 * <p>
 * 先子集后扩展：首批 12 条种子（管理类 + 失能相关 + 1 条直接判定），全部后台可配、可停用，
 * 后续按 GB 48014—2026 官方清单补（Q-233 取证暂停）。系统只留痕，不自动判定物理合规。
 *
 * @author itxinfei-eldercare
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel("重大事故隐患要素库")
public class HazardElement extends BaseEntity {

    @ApiModelProperty(value = "要素编码（唯一，如 HZ-DAY-01）", required = true)
    private String elementCode;

    @ApiModelProperty(value = "要素名称", required = true)
    private String elementName;

    @ApiModelProperty("类型：1直接判定/2综合判定/3排除（GB 48014）")
    private String elementType;

    @ApiModelProperty("分类：管理类/设施类/消防类/食品类/其他（待 Q-233 细化）")
    private String category;

    @ApiModelProperty("核查周期（天，可配，待业务确认）")
    private Integer checkCycleDays;

    @ApiModelProperty("是否启用：0启用/1停用")
    private String enabled;

    @ApiModelProperty("排序")
    private Integer sortNo;

    @ApiModelProperty("依据出处（标准条款，待复核）")
    private String sourceBasis;

    @ApiModelProperty("备注")
    private String remark;

    @ApiModelProperty("删除标记：0正常/1删除")
    private String delFlag;

    // ---- 以下仅为查询条件（不入库） ----

    @JsonIgnore
    @ApiModelProperty(hidden = true)
    private String keyword;
}
