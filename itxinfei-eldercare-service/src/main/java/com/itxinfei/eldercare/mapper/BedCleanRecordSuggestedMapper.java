package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.BedCleanRecordSuggested;
import com.itxinfei.eldercare.vo.BedCleanRecordVo;
import org.apache.ibatis.annotations.Mapper;

/**
 * 床位清洁交接留痕 Mapper（14.5 FR-3.27.01）。
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface BedCleanRecordSuggestedMapper {

    /**
     * 新增留痕。
     */
    int insert(BedCleanRecordSuggested record);

    /**
     * 分页查询留痕（配合 PageHelper.startPage 使用）。
     */
    Page<BedCleanRecordVo> selectPage(BedCleanRecordSuggested query);
}
