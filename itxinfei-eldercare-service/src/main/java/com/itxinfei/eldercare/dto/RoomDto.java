package com.itxinfei.eldercare.dto;

import com.itxinfei.eldercare.base.BaseDto;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Data
@ApiModel(value = "RoomDto", description = "客房信息")
public class RoomDto extends BaseDto {

    /**
     * 客房编号
     */
    @ApiModelProperty(value = "客房编号")
    @NotBlank(message = "客房编号不能为空")
    private String code;

    /**
     * 客房排序
     */
    @ApiModelProperty(value = "客房排序")
    private Integer sort;

    /**
     * 客房类型名称
     */
    @ApiModelProperty(value = "客房类型名称")
    @NotBlank(message = "客房类型名称不能为空")
    private String typeName;

    /**
     * 楼层id
     */
    @ApiModelProperty(value = "楼层id")
    @NotNull(message = "楼层id不能为空")
    private Long floorId;
}
