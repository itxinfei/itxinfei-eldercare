package com.itxinfei.eldercare.entity;

import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 系统参数（表 config_suggested，14.5.91 / FR-3.21.02）
 *
 * @author itxinfei-eldercare
 */
@EqualsAndHashCode(callSuper = true)
@Data
@ApiModel(description = "系统参数")
public class SysConfig extends BaseEntity {

    @ApiModelProperty(value = "参数键，如 system.name")
    private String configKey;

    @ApiModelProperty(value = "参数值")
    private String configValue;

    @ApiModelProperty(value = "参数名称")
    private String configName;

    @ApiModelProperty(value = "参数类型：系统 / 业务")
    private String configType;

    @ApiModelProperty(value = "是否加密存储：0 否 / 1 是（待 Q-175）")
    private String isEncrypted;

    @ApiModelProperty(value = "状态：0 正常 / 1 停用")
    private String status;

    @ApiModelProperty(value = "逻辑删除：0 正常 / 2 删除")
    private String delFlag;
}
