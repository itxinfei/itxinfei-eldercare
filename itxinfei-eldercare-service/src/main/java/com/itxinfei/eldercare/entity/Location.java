package com.itxinfei.eldercare.entity;

import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 库位（FR-3.19.02 / 14.5.88，表 location_suggested，编码规则待 Q-169）
 *
 * @author itxinfei-eldercare
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel(description = "库位")
public class Location extends BaseEntity {

    @ApiModelProperty(value = "库位编码")
    private String locationCode;

    @ApiModelProperty(value = "所属仓库 id")
    private Long warehouseId;

    @ApiModelProperty(value = "状态：0 停用 / 1 启用")
    private Integer status;

    @ApiModelProperty(value = "逻辑删除：0 正常 / 2 删除")
    private String delFlag;

    @ApiModelProperty(value = "仓库名称（列表展示用，非表字段）")
    private String warehouseName;
}
