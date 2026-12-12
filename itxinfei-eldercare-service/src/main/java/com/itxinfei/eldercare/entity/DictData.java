package com.itxinfei.eldercare.entity;

import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 字典数据（表 dict_data_suggested，14.5.90 / FR-3.21.01）
 *
 * @author itxinfei-eldercare
 */
@EqualsAndHashCode(callSuper = true)
@Data
@ApiModel(description = "字典数据")
public class DictData extends BaseEntity {

    @ApiModelProperty(value = "字典类型键")
    private String dictType;

    @ApiModelProperty(value = "字典值")
    private String dictValue;

    @ApiModelProperty(value = "展示文案")
    private String dictLabel;

    @ApiModelProperty(value = "排序")
    private Integer dictSort;

    @ApiModelProperty(value = "状态：0 正常 / 1 停用")
    private String status;

    @ApiModelProperty(value = "逻辑删除：0 正常 / 2 删除")
    private String delFlag;
}
