package com.itxinfei.eldercare.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 库存台账（FR-3.19.02 / 14.5.88，表 stock_suggested）
 * 粒度：material_id + location_id（建议值待 Q-169）；FR-3.19.03 实时查询数据源。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel(description = "库存台账")
public class MaterialStock implements Serializable {

    @ApiModelProperty(value = "主键")
    private Long id;

    @ApiModelProperty(value = "物资 id")
    private Long materialId;

    @ApiModelProperty(value = "库位 id")
    private Long locationId;

    @ApiModelProperty(value = "当前库存")
    private Integer quantity;

    @ApiModelProperty(value = "乐观锁版本")
    private Integer version;

    @ApiModelProperty(value = "更新时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updateTime;

    // ---- 以下为联表展示字段（非 stock_suggested 表字段）----
    @ApiModelProperty(value = "物资编码")
    private String materialCode;

    @ApiModelProperty(value = "物资名称")
    private String materialName;

    @ApiModelProperty(value = "安全库存阈值")
    private Integer safetyStock;

    @ApiModelProperty(value = "仓库 id")
    private Long warehouseId;

    @ApiModelProperty(value = "仓库名称")
    private String warehouseName;

    @ApiModelProperty(value = "库位编码")
    private String locationCode;

    @ApiModelProperty(value = "预警等级：0 正常 / 1 低库存 / 2 缺货（派生值，待 Q-171）")
    private Integer warnLevel;
}
