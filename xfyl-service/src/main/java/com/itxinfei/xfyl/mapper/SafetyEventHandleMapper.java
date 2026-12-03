package com.itxinfei.xfyl.mapper;

import com.itxinfei.xfyl.entity.SafetyEventHandle;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 安全事件处置轨迹 Mapper（14.5.115 / FR-3.30.04 F14）
 *
 * @author xfyl
 */
@Mapper
public interface SafetyEventHandleMapper {

    int insert(SafetyEventHandle entity);

    List<SafetyEventHandle> selectByEventId(@Param("eventId") Long eventId);
}
