package com.itxinfei.eldercare.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.AiKnowledge;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 知识库条目 Mapper。
 */
@Mapper
public interface AiKnowledgeMapper extends BaseMapper<AiKnowledge> {

    /**
     * 分页查询
     *
     * @param title    标题（模糊）
     * @param category 分类
     * @return 分页结果
     */
    Page<AiKnowledge> page(@Param("title") String title, @Param("category") String category);

    /**
     * 按关键词检索启用的知识条目（以关键词作为 OR 匹配条件）
     *
     * @param keyword 关键词
     * @return 知识条目列表
     */
    List<AiKnowledge> selectByKeyword(@Param("keyword") String keyword);

    /**
     * 查询全部启用的知识条目（用于 mock 模式内存关键词匹配，避免逐条查询）
     *
     * @return 知识条目列表
     */
    List<AiKnowledge> selectAllEnabled();

}
