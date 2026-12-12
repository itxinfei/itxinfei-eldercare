package com.itxinfei.eldercare.dto;

import com.itxinfei.eldercare.base.BaseDto;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

@Data
@ApiModel(description = "房型信息")
public class RoomTypeDto extends BaseDto {

    /**
     * 房型名称
     */
    @ApiModelProperty(value = "房型名称", example = "豪华大床房")
    @NotBlank(message = "房型名称不能为空")
    private String name;

    /**
     * 床位数量
     */
    @ApiModelProperty(value = "床位数量", example = "2")
    @NotNull(message = "床位数量不能为空")
    private Integer bedCount;

    /**
     * 床位费用
     */
    @ApiModelProperty(value = "床位费用", example = "399.99")
    @NotNull(message = "床位费用不能为空")
    private BigDecimal price;

    /**
     * 介绍
     */
    @ApiModelProperty(value = "介绍", example = "简短的房型介绍")
    private String introduction;

    /**
     * 照片
     */
    @ApiModelProperty(value = "照片", example = "http://image.com/roomtype.jpg")
    private String photo;

    /**
     * 类型名称
     */
    @ApiModelProperty(value = "类型名称", example = "豪华型")
    @NotBlank(message = "类型名称不能为空")
    private String typeName;

    /**
     * 状态，0：禁用，1：启用
     */
    @ApiModelProperty(value = "状态，0：禁用，1：启用", example = "1")
    private Integer status;
}
