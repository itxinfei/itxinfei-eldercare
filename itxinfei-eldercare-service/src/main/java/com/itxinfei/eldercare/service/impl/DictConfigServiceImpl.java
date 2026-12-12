package com.itxinfei.eldercare.service.impl;

import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.DictDataDto;
import com.itxinfei.eldercare.dto.DictTypeDto;
import com.itxinfei.eldercare.entity.DictData;
import com.itxinfei.eldercare.entity.DictType;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.DictDataMapper;
import com.itxinfei.eldercare.mapper.DictTypeMapper;
import com.itxinfei.eldercare.service.DictConfigService;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.util.List;

/**
 * 数据字典 ServiceImpl（14.5.90）
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Service
public class DictConfigServiceImpl implements DictConfigService {

    @Resource
    private DictTypeMapper dictTypeMapper;
    @Resource
    private DictDataMapper dictDataMapper;

    @Override
    public PageResponse<DictType> typePage(DictType query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<DictType> page = dictTypeMapper.selectPage(query);
        return PageResponse.of(page, DictType.class);
    }

    @Override
    public DictType typeGetById(Long id) {
        DictType entity = dictTypeMapper.selectById(id);
        if (entity == null) {
            throw new BaseException("字典类型不存在");
        }
        return entity;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long typeSave(DictTypeDto dto) {
        if (dictTypeMapper.selectByType(dto.getDictType()) != null) {
            throw new BaseException("字典类型已存在：" + dto.getDictType());
        }
        DictType entity = new DictType();
        entity.setDictType(dto.getDictType());
        entity.setDictName(dto.getDictName());
        entity.setStatus(dto.getStatus());
        entity.setRemark(dto.getRemark());
        entity.setCreateBy(UserThreadLocal.getUserId());
        entity.setUpdateBy(UserThreadLocal.getUserId());
        dictTypeMapper.insert(entity);
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void typeUpdate(DictTypeDto dto) {
        if (dto.getId() == null) {
            throw new BaseException("字典类型id不能为空");
        }
        typeGetById(dto.getId());
        DictType entity = new DictType();
        entity.setId(dto.getId());
        entity.setDictName(dto.getDictName());
        entity.setStatus(dto.getStatus());
        entity.setRemark(dto.getRemark());
        entity.setUpdateBy(UserThreadLocal.getUserId());
        dictTypeMapper.updateById(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void typeRemove(Long[] ids) {
        if (ids == null || ids.length == 0) {
            throw new BaseException("请选择要删除的字典类型");
        }
        dictTypeMapper.deleteByIds(ids);
    }

    @Override
    public PageResponse<DictData> dataPage(DictData query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<DictData> page = dictDataMapper.selectPage(query);
        return PageResponse.of(page, DictData.class);
    }

    @Override
    public DictData dataGetById(Long id) {
        DictData entity = dictDataMapper.selectById(id);
        if (entity == null) {
            throw new BaseException("字典数据不存在");
        }
        return entity;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long dataSave(DictDataDto dto) {
        if (dictTypeMapper.selectByType(dto.getDictType()) == null) {
            throw new BaseException("字典类型不存在：" + dto.getDictType());
        }
        DictData probe = new DictData();
        probe.setDictType(dto.getDictType());
        probe.setDictValue(dto.getDictValue());
        if (!dictDataMapper.selectList(probe).isEmpty()) {
            throw new BaseException("字典值已存在：" + dto.getDictValue());
        }
        DictData entity = new DictData();
        entity.setDictType(dto.getDictType());
        entity.setDictValue(dto.getDictValue());
        entity.setDictLabel(dto.getDictLabel());
        entity.setDictSort(dto.getDictSort());
        entity.setStatus(dto.getStatus());
        entity.setRemark(dto.getRemark());
        entity.setCreateBy(UserThreadLocal.getUserId());
        entity.setUpdateBy(UserThreadLocal.getUserId());
        dictDataMapper.insert(entity);
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void dataUpdate(DictDataDto dto) {
        if (dto.getId() == null) {
            throw new BaseException("字典数据id不能为空");
        }
        dataGetById(dto.getId());
        DictData entity = new DictData();
        entity.setId(dto.getId());
        entity.setDictValue(dto.getDictValue());
        entity.setDictLabel(dto.getDictLabel());
        entity.setDictSort(dto.getDictSort());
        entity.setStatus(dto.getStatus());
        entity.setRemark(dto.getRemark());
        entity.setUpdateBy(UserThreadLocal.getUserId());
        dictDataMapper.updateById(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void dataRemove(Long[] ids) {
        if (ids == null || ids.length == 0) {
            throw new BaseException("请选择要删除的字典数据");
        }
        dictDataMapper.deleteByIds(ids);
    }

    @Override
    public List<DictData> dataListByType(String dictType) {
        DictData probe = new DictData();
        probe.setDictType(dictType);
        probe.setStatus("0");
        return dictDataMapper.selectList(probe);
    }
}
