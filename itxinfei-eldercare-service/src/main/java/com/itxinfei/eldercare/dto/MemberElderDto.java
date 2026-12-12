
package com.itxinfei.eldercare.dto;

import com.itxinfei.eldercare.base.BaseDto;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 客户老人关联实体类
 */
@Data
@ApiModel(value = "MemberElderDto", description = "客户老人关联实体类")
public class MemberElderDto extends BaseDto {

    /**
     * 客户id
     */
    @ApiModelProperty(value = "客户id")
    @NotNull(message = "客户id不能为空")
    private Long memberId;

    /**
     * 老人id
     */
    @ApiModelProperty(value = "老人id")
    @NotNull(message = "老人id不能为空")
    private Long elderId;



    /**
     * 姓名
     */
    @ApiModelProperty(value = "姓名")
    @NotBlank(message = "姓名不能为空")
    private String name;

    /**
     * 身份证号
     */
    @ApiModelProperty(value = "身份证号")
    @NotBlank(message = "身份证号不能为空")
    private String idCard;

    /**
     * 手机号
     */
    @ApiModelProperty(value = "手机号")
    @NotBlank(message = "手机号不能为空")
    private String phone;


    /**
     * 关系
     */
    @ApiModelProperty(value = "关系")
    private String refName;

    /**
     * 关系Id
     */
    @ApiModelProperty(value = "关系Id")
    private String refId;
}


