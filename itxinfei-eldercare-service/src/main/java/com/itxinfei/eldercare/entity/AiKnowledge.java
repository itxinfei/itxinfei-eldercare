package com.itxinfei.eldercare.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.itxinfei.eldercare.base.BaseEntity;
import lombok.Data;

/**
 * AI 知识库条目实体。
 * <p>
 * 存放养老业务问答知识（如入住流程、费用说明、护理项目等），
 * 供智能助手检索后生成回答，是知识库 RAG 的语料来源。
 */
@Data
@TableName("ai_knowledge")
public class AiKnowledge extends BaseEntity {

    /**
     * 知识标题
     */
    private String title;

    /**
     * 知识内容
     */
    private String content;

    /**
     * 分类（如：入住、费用、护理、退住）
     */
    private String category;

    /**
     * 检索关键词，多个以英文逗号分隔
     */
    private String keywords;

    /**
     * 状态：0 停用，1 启用
     */
    private Integer status;

}
