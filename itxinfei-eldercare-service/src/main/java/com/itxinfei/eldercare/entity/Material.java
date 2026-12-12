package com.itxinfei.eldercare.entity;

import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 物资档案（表 material_suggested，14.5.87 / FR-3.19.01；入库/出库/库存预警主数据源）
 *
 * <p>口径：v1.1-20 F05/F06/F07/F10/F11 建议值（待业务确认 Q-166/Q-171）；
 * 物资编码唯一；safety_stock 为 FR-3.19.03 低库存预警阈值（低于等于进入预警）。
 *
 * @author itxinfei-eldercare
 */
@EqualsAndHashCode(callSuper = true)
@Data
@ApiModel(description = "物资档案")
public class Material extends BaseEntity {

    @ApiModelProperty(value = "物资编码（唯一）")
    private String materialCode;

    @ApiModelProperty(value = "物资名称")
    private String materialName;

    @ApiModelProperty(value = "分类 id")
    private Long categoryId;

    @ApiModelProperty(value = "供应商 id")
    private Long supplierId;

    @ApiModelProperty(value = "计量单位")
    private String unit;

    @ApiModelProperty(value = "参考单价")
    private BigDecimal unitPrice;

    @ApiModelProperty(value = "安全库存阈值（FR-3.19.03 预警用，待 Q-171）")
    private Integer safetyStock;

    @ApiModelProperty(value = "状态：0 停用 / 1 启用")
    private Integer status;

    @ApiModelProperty(value = "乐观锁版本号")
    private Integer version;

    @ApiModelProperty(value = "逻辑删除：0 正常 / 2 删除")
    private String delFlag;
}
