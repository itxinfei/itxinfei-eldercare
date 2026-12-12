package com.itxinfei.eldercare.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 隐患要素保存入参（新增 / 修改，14.5.124 / FR-3.30.07）。
 * <p>
 * id 为空走新增，非空走修改（仅允许改可配字段，element_code 一经创建不可改，避免与历史核查记录脱节）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("隐患要素保存入参")
public class HazardElementSaveDto {

    @ApiModelProperty("要素ID（修改时必填）")
    private Long id;

    @ApiModelProperty(value = "要素编码（新增必填，唯一）", required = true)
    private String elementCode;

    @ApiModelProperty(value = "要素名称", required = true)
    private String elementName;

    @ApiModelProperty(value = "类型：1直接判定/2综合判定/3排除", required = true)
    private String elementType;

    @ApiModelProperty("分类：管理类/设施类/消防类/食品类/其他")
    private String category;

    @ApiModelProperty("核查周期（天）")
    private Integer checkCycleDays;

    @ApiModelProperty("是否启用：0启用/1停用")
    private String enabled;

    @ApiModelProperty("排序")
    private Integer sortNo;

    @ApiModelProperty("依据出处（标准条款）")
    private String sourceBasis;

    @ApiModelProperty("备注")
    private String remark;
}
