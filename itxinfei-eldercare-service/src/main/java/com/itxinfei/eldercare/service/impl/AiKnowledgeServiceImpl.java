package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.AiKnowledgeDto;
import com.itxinfei.eldercare.entity.AiKnowledge;
import com.itxinfei.eldercare.mapper.AiKnowledgeMapper;
import com.itxinfei.eldercare.service.AiKnowledgeService;
import com.itxinfei.eldercare.utils.DefaultValueUtil;
import com.itxinfei.eldercare.vo.AiKnowledgeVo;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;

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
        aiKnowledge.setStatus(DefaultValueUtil.defaultStatus(aiKnowledge.getStatus()));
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
        // 修改点：知识不存在时返回 null，避免 NPE
        if (aiKnowledge == null) {
            return null;
        }
        return BeanUtil.toBean(aiKnowledge, AiKnowledgeVo.class);
    }
}
