package com.itxinfei.eldercare.entity;

import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 字典类型（表 dict_type_suggested，14.5.90 / FR-3.21.01）
 *
 * @author itxinfei-eldercare
 */
@EqualsAndHashCode(callSuper = true)
@Data
@ApiModel(description = "字典类型")
public class DictType extends BaseEntity {

    @ApiModelProperty(value = "字典类型键，如 bed_status")
    private String dictType;

    @ApiModelProperty(value = "字典类型名称")
    private String dictName;

    @ApiModelProperty(value = "状态：0 正常 / 1 停用")
    private String status;

    @ApiModelProperty(value = "逻辑删除：0 正常 / 2 删除")
    private String delFlag;
}
