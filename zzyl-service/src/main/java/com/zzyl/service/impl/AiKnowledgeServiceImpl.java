package com.zzyl.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.zzyl.base.PageResponse;
import com.zzyl.dto.AiKnowledgeDto;
import com.zzyl.entity.AiKnowledge;
import com.zzyl.mapper.AiKnowledgeMapper;
import com.zzyl.service.AiKnowledgeService;
import com.zzyl.vo.AiKnowledgeVo;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;

/**
 * 知识库服务实现。
 */
@Service
public class AiKnowledgeServiceImpl implements AiKnowledgeService {

    @Resource
    private AiKnowledgeMapper aiKnowledgeMapper;

    @Override
    public PageResponse<AiKnowledgeVo> page(Integer pageNum, Integer pageSize, String title, String category) {
        PageHelper.startPage(pageNum, pageSize);
        Page<AiKnowledge> page = aiKnowledgeMapper.page(title, category);
        return PageResponse.of(page, AiKnowledgeVo.class);
    }

    @Override
    public void insert(AiKnowledgeDto aiKnowledgeDto) {
        AiKnowledge aiKnowledge = BeanUtil.toBean(aiKnowledgeDto, AiKnowledge.class);
        aiKnowledge.setStatus(defaultStatus(aiKnowledge.getStatus()));
        aiKnowledgeMapper.insert(aiKnowledge);
    }

    @Override
    public void update(Long id, AiKnowledgeDto aiKnowledgeDto) {
        // 修改点：以路径参数 id 为准覆盖请求体 id，防止越权修改他人条目
        AiKnowledge aiKnowledge = BeanUtil.toBean(aiKnowledgeDto, AiKnowledge.class);
        aiKnowledge.setId(id);
        aiKnowledgeMapper.updateById(aiKnowledge);
    }

    @Override
    public void delete(Long id) {
        aiKnowledgeMapper.deleteById(id);
    }

    @Override
    public AiKnowledgeVo detail(Long id) {
        AiKnowledge aiKnowledge = aiKnowledgeMapper.selectById(id);
        return BeanUtil.toBean(aiKnowledge, AiKnowledgeVo.class);
    }

    /**
     * 状态默认值：新增时未传则启用。
     *
     * @param status 传入状态
     * @return 默认 1（启用）
     */
    private Integer defaultStatus(Integer status) {
        return status == null ? 1 : status;
    }
}
