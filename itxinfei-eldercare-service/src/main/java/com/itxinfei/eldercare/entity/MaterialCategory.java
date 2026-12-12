package com.itxinfei.eldercare.entity;

import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 物资分类（表 material_category_suggested，14.5.87 / FR-3.19.01）
 *
 * <p>口径：v1.1-20 F06/F07 建议值（待业务确认 Q-166）；分类支持两级，parent_id=0 表示一级。
 *
 * @author itxinfei-eldercare
 */
@EqualsAndHashCode(callSuper = true)
@Data
@ApiModel(description = "物资分类")
public class MaterialCategory extends BaseEntity {

    @ApiModelProperty(value = "分类名称")
    private String categoryName;

    @ApiModelProperty(value = "父分类 id，0 表示一级分类")
    private Long parentId;

    @ApiModelProperty(value = "状态：0 停用 / 1 启用")
    private Integer status;

    @ApiModelProperty(value = "排序号")
    private Integer sortNo;

    @ApiModelProperty(value = "逻辑删除：0 正常 / 2 删除")
    private String delFlag;
}
