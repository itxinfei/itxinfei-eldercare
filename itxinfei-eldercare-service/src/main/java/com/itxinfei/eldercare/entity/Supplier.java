package com.itxinfei.eldercare.entity;

import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 供应商（表 supplier_suggested，14.5.87 / FR-3.19.01）
 *
 * <p>口径：v1.1-20 F05/F06/F07 建议值（待业务确认 Q-166）；供应商名称唯一。
 *
 * @author itxinfei-eldercare
 */
@EqualsAndHashCode(callSuper = true)
@Data
@ApiModel(description = "供应商")
public class Supplier extends BaseEntity {

    @ApiModelProperty(value = "供应商名称（唯一）")
    private String supplierName;

    @ApiModelProperty(value = "联系人及电话")
    private String contact;

    @ApiModelProperty(value = "状态：0 停用 / 1 启用")
    private Integer status;

    @ApiModelProperty(value = "逻辑删除：0 正常 / 2 删除")
    private String delFlag;
}
