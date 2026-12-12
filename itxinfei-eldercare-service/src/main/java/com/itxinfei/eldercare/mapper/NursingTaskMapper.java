package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.NursingTask;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface NursingTaskMapper {

    int deleteByExample(NursingTask example);

    int deleteByPrimaryKey(Long id);

    int insert(NursingTask record);

    int insertSelective(NursingTask record);


    NursingTask selectByPrimaryKey(Long id);

    int updateByPrimaryKeySelective(NursingTask record);

    @Update("update nursing_task set nursing_id = #{elderId} where elder_id = #{elderId} ")
    int updateByElderId(Long elderId, Long nursingId);

    List<NursingTask> selectByIds(List<Long> ids);

    int updateByPrimaryKey(NursingTask record);

    int batchInsert(@Param("list") List<NursingTask> list);

    /**
     * 统计某老人在指定时间区间内已生成的护理任务数，用于月度任务生成的幂等判断，
     * 防止 XXL-Job 重试/补跑导致同一批任务被重复插入
     *
     * @param elderId    老人ID
     * @param rangeStart 预计执行时间区间起（含）
     * @param rangeEnd   预计执行时间区间止（含）
     * @return 区间内已有任务数
     */
    // 修改点：加 task_type = 2 过滤——原实现未过滤任务类型，订单驱动任务(type=1)被计入
    // 月度幂等统计，老人当月有任一订单任务即误判"已生成"跳过，导致整月计划任务漏派。
    @Select("select count(1) from nursing_task where elder_id = #{elderId} " +
            "and task_type = 2 " +
            "and estimated_server_time >= #{rangeStart} and estimated_server_time <= #{rangeEnd}")
    int countByElderAndTimeRange(@Param("elderId") Long elderId,
                                 @Param("rangeStart") LocalDateTime rangeStart,
                                 @Param("rangeEnd") LocalDateTime rangeEnd);

    Page<NursingTask> selectByParams(@Param("elderName") String elderName, @Param("nurseId") Long nurseId, @Param("projectId") Long projectId, @Param("startTime") LocalDateTime startTime, @Param("endTime") LocalDateTime endTime, @Param("status") Integer status);

    void updateByBillNoSelective(@Param("roleIds") List<String> roleIds);
}