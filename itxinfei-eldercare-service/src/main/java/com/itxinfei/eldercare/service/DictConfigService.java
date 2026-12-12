package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.DictDataDto;
import com.itxinfei.eldercare.dto.DictTypeDto;
import com.itxinfei.eldercare.entity.DictData;
import com.itxinfei.eldercare.entity.DictType;

import java.util.List;

/**
 * 数据字典 Service（14.5.90 / FR-3.21.01）
 *
 * @author itxinfei-eldercare
 */
public interface DictConfigService {

    PageResponse<DictType> typePage(DictType query, Integer pageNum, Integer pageSize);

    DictType typeGetById(Long id);

    Long typeSave(DictTypeDto dto);

    void typeUpdate(DictTypeDto dto);

    void typeRemove(Long[] ids);

    PageResponse<DictData> dataPage(DictData query, Integer pageNum, Integer pageSize);

    DictData dataGetById(Long id);

    Long dataSave(DictDataDto dto);

    void dataUpdate(DictDataDto dto);

    void dataRemove(Long[] ids);

    /**
     * 按类型取启用项（按 dictSort 升序），供各模块下拉复用
     */
    List<DictData> dataListByType(String dictType);
}
