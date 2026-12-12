package com.itxinfei.eldercare.service.impl;

import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.SysConfigDto;
import com.itxinfei.eldercare.entity.SysConfig;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.SysConfigMapper;
import com.itxinfei.eldercare.service.SysConfigService;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;

/**
 * 系统参数 ServiceImpl（14.5.91）
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Service
public class SysConfigServiceImpl implements SysConfigService {

    @Resource
    private SysConfigMapper configMapper;

    @Override
    public PageResponse<SysConfig> page(SysConfig query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<SysConfig> page = configMapper.selectPage(query);
        return PageResponse.of(page, SysConfig.class);
    }

    @Override
    public SysConfig getById(Long id) {
        SysConfig entity = configMapper.selectById(id);
        if (entity == null) {
            throw new BaseException("参数不存在");
        }
        return entity;
    }

    @Override
    public String getValue(String configKey) {
        SysConfig entity = configMapper.selectByKey(configKey);
        if (entity == null || !"0".equals(entity.getStatus())) {
            return null;
        }
        return entity.getConfigValue();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long save(SysConfigDto dto) {
        if (configMapper.selectByKey(dto.getConfigKey()) != null) {
            throw new BaseException("参数键已存在：" + dto.getConfigKey());
        }
        SysConfig entity = new SysConfig();
        entity.setConfigKey(dto.getConfigKey());
        entity.setConfigValue(dto.getConfigValue());
        entity.setConfigName(dto.getConfigName());
        entity.setConfigType(dto.getConfigType());
        entity.setIsEncrypted(dto.getIsEncrypted());
        entity.setStatus(dto.getStatus());
        entity.setRemark(dto.getRemark());
        entity.setCreateBy(UserThreadLocal.getUserId());
        entity.setUpdateBy(UserThreadLocal.getUserId());
        configMapper.insert(entity);
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(SysConfigDto dto) {
        if (dto.getId() == null) {
            throw new BaseException("参数id不能为空");
        }
        getById(dto.getId());
        SysConfig entity = new SysConfig();
        entity.setId(dto.getId());
        entity.setConfigValue(dto.getConfigValue());
        entity.setConfigName(dto.getConfigName());
        entity.setConfigType(dto.getConfigType());
        entity.setIsEncrypted(dto.getIsEncrypted());
        entity.setStatus(dto.getStatus());
        entity.setRemark(dto.getRemark());
        entity.setUpdateBy(UserThreadLocal.getUserId());
        configMapper.updateById(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long[] ids) {
        if (ids == null || ids.length == 0) {
            throw new BaseException("请选择要删除的参数");
        }
        configMapper.deleteByIds(ids);
    }
}
