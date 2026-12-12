package com.itxinfei.eldercare.vo;

import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 知识库条目 VO。
 */
@Data
@ApiModel(description = "知识库条目")
public class AiKnowledgeVo extends BaseEntity {

    /**
     * 知识标题
     */
    @ApiModelProperty(value = "知识标题")
    private String title;

    /**
     * 知识内容
     */
    @ApiModelProperty(value = "知识内容")
    private String content;

    /**
     * 分类（如：入住、费用、护理、退住）
     */
    @ApiModelProperty(value = "分类")
    private String category;

    /**
     * 检索关键词，多个以英文逗号分隔
     */
    @ApiModelProperty(value = "检索关键词")
    private String keywords;

    /**
     * 状态：0 停用，1 启用
     */
    @ApiModelProperty(value = "状态")
    private Integer status;

}
