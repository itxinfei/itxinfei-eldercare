package com.itxinfei.eldercare.dto;

import com.itxinfei.eldercare.base.BaseDto;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Data
public class FloorDto extends BaseDto {

    /**
     * 楼层名称
     */
    @ApiModelProperty(value = "楼层名称")
    @NotBlank(message = "楼层名称不能为空")
    private String name;

    /**
     * 楼层编号
     */
    @ApiModelProperty(value = "楼层编号")
    @NotNull(message = "楼层编号不能为空")
    private Integer code;
}
