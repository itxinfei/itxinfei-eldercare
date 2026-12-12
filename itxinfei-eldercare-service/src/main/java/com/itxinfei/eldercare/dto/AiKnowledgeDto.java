package com.itxinfei.eldercare.dto;

import com.itxinfei.eldercare.base.BaseDto;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 知识库条目 DTO。
 */
@Data
@ApiModel(description = "知识库条目")
public class AiKnowledgeDto extends BaseDto {

    /**
     * 知识标题
     */
    @NotBlank(message = "知识标题不能为空")
    @Size(max = 100, message = "知识标题不能超过100个字符")
    @ApiModelProperty(value = "知识标题", required = true)
    private String title;

    /**
     * 知识内容
     */
    @NotBlank(message = "知识内容不能为空")
    @Size(max = 4000, message = "知识内容不能超过4000个字符")
    @ApiModelProperty(value = "知识内容", required = true)
    private String content;

    /**
     * 分类（如：入住、费用、护理、退住）
     */
    @Size(max = 50, message = "分类不能超过50个字符")
    @ApiModelProperty(value = "分类")
    private String category;

    /**
     * 检索关键词，多个以英文逗号分隔
     */
    @Size(max = 200, message = "关键词不能超过200个字符")
    @ApiModelProperty(value = "检索关键词")
    private String keywords;

    /**
     * 状态：0 停用，1 启用
     */
    @ApiModelProperty(value = "状态")
    private Integer status;

}
