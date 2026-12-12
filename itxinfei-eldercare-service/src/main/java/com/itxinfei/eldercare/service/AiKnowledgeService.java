package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.AiKnowledgeDto;
import com.itxinfei.eldercare.vo.AiKnowledgeVo;

/**
 * 知识库服务接口。
 */
public interface AiKnowledgeService {

    /**
     * 分页查询知识条目。
     *
     * @param pageNum  页码
     * @param pageSize 每页数量
     * @param title    标题（模糊）
     * @param category 分类
     * @return 分页结果
     */
    PageResponse<AiKnowledgeVo> page(Integer pageNum, Integer pageSize, String title, String category);

    /**
     * 新增知识条目。
     *
     * @param aiKnowledgeDto 知识条目
     */
    void insert(AiKnowledgeDto aiKnowledgeDto);

    /**
     * 修改知识条目。
     *
     * @param id              主键
     * @param aiKnowledgeDto 知识条目
     */
    void update(Long id, AiKnowledgeDto aiKnowledgeDto);

    /**
     * 删除知识条目。
     *
     * @param id 主键
     */
    void delete(Long id);

    /**
     * 查询知识条目详情。
     *
     * @param id 主键
     * @return 知识条目
     */
    AiKnowledgeVo detail(Long id);

}
