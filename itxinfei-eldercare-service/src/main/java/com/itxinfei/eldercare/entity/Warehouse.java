package com.itxinfei.eldercare.entity;

import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 仓库（FR-3.19.02 / 14.5.88，表 warehouse_suggested，建议值待 Q-168）
 *
 * @author itxinfei-eldercare
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel(description = "仓库")
public class Warehouse extends BaseEntity {

    @ApiModelProperty(value = "仓库名称")
    private String warehouseName;

    @ApiModelProperty(value = "状态：0 停用 / 1 启用")
    private Integer status;

    @ApiModelProperty(value = "逻辑删除：0 正常 / 2 删除")
    private String delFlag;
}
