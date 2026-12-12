package com.itxinfei.eldercare.enums;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;

/**
 * 床位状态枚举（FR-3.27 扩展四态）。
 * <p>
 * 口径：竞品原文为 0空闲/1占用/2待打扫；itxinfei-eldercare 既有代码把 2 用作「预定中」
 * （入住配置 tryOccupyBed 原子占床 0→2、签约转 1、换床释放 2→0）。
 * 本次保留 2=预定中，新增 3=待打扫，差异登记在 docs/sql/fr327_bed_clean.sql 头注释，
 * 如业务确认统一为竞品三态须另立变更同步切换入住链路。
 *
 * @author itxinfei-eldercare
 */
@ApiModel(description = "床位状态枚举")
public enum BedStatus {
    @ApiModelProperty(value = "空闲")
    FREE(0, "空闲"),
    @ApiModelProperty(value = "已入住")
    OCCUPIED(1, "已入住"),
    @ApiModelProperty(value = "预定中")
    RESERVED(2, "预定中"),
    @ApiModelProperty(value = "待打扫")
    PENDING_CLEAN(3, "待打扫");

    private final Integer ordinal;
    private final String name;

    BedStatus(Integer ordinal, String name) {
        this.ordinal = ordinal;
        this.name = name;
    }

    public Integer getOrdinal() {
        return ordinal;
    }

    public String getName() {
        return name;
    }
}
