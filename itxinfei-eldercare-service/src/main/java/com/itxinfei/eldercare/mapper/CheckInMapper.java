package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.CheckIn;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface CheckInMapper {

    int deleteByPrimaryKey(Long id);

    int insert(CheckIn record);

    int insertSelective(CheckIn record);

    CheckIn selectByCheckInCode(String checkInCode);

    CheckIn selectByUserId(String userId);

    int updateByPrimaryKeySelective(CheckIn checkIn);

    int updateByPrimaryKeyWithBLOBs(CheckIn record);

    int updateByPrimaryKey(CheckIn record);

    int batchInsert(@Param("list") List<CheckIn> list);

    /**
     * 修改点：CAS 状态推进——仅当 flow_status 仍为期望值时更新为目标值，否则返回 0。
     * 阻断并发/重复提交导致的状态回退（参照 RetreatMapper.casFlowStatus 模式）。
     *
     * @param id               入住单主键
     * @param expectFlowStatus 期望的当前状态
     * @param flowStatus       目标状态
     * @return 影响行数（0 表示状态已被他人变更）
     */
    @Update("update check_in set flow_status = #{flowStatus} "
            + "where id = #{id} and flow_status = #{expectFlowStatus}")
    int casFlowStatus(@Param("id") long id,
                      @Param("expectFlowStatus") Integer expectFlowStatus,
                      @Param("flowStatus") Integer flowStatus);


    Page<CheckIn> selectByPage(@Param("checkInCode")String checkInCode, @Param("name")String name, @Param("idCardNo")String idCardNo, @Param("startTime") LocalDateTime startTime, @Param("endTime")LocalDateTime endTime, @Param("applicatId") Long applicatId, @Param("deptNo") String deptNo, @Param("scope") String scope);

    CheckIn selectByPrimaryKey(Long id);
}