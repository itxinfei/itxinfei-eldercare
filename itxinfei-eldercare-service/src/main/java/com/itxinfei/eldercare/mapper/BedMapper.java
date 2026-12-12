package com.itxinfei.eldercare.mapper;

import com.itxinfei.eldercare.entity.Bed;
import com.itxinfei.eldercare.vo.BedVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface BedMapper {
    /**
     * 增加床位
     * @param bed 床位对象
     */
    void addBed(Bed bed);

    /**
     * 根据id删除床位
     * @param id 床位id
     */
    void deleteBedById(Long id);

    /**
     * 更新床位信息
     * @param bed 床位对象
     */
    void updateBed(Bed bed);

    /**
     * 根据id获取床位信息
     * @param id 床位id
     * @return 床位对象
     */
    Bed getBedById(Long id);

    /**
     * 根据id获取床位信息
     * @param bedNumber 床位id
     * @return 床位对象
     */
    Bed getBedByNum(String bedNumber);

    /**
     * 获取所有床位信息
     * @return 床位对象列表
     */
    List<Bed> getAllBeds();

    /**
     * 根据房间id获取床位信息列表
     * @param roomId 房间id
     * @return 床位对象列表
     */
    List<BedVo> getBedsByRoomId(Long roomId); // 新增方法，根据房间id查询床位

    /**
     * 原子预定床位：仅当床位当前为空闲(0)时才置为预定中(2)。
     * 利用数据库行锁，使并发入住只有一个请求能成功，杜绝"先查空闲再更新"导致的一床两卖。
     *
     * @param bedId      床位ID
     * @param updateTime 更新时间
     * @param updateBy   更新人
     * @return 影响行数：1 预定成功；0 床位已非空闲（被并发抢占或已入住）
     */
    @Update("update bed set bed_status = 2, update_time = #{updateTime}, update_by = #{updateBy} " +
            "where id = #{bedId} and bed_status = 0")
    int tryOccupyBed(@Param("bedId") Long bedId,
                     @Param("updateTime") LocalDateTime updateTime,
                     @Param("updateBy") Long updateBy);

    /**
     * FR-3.27：退住结算完成后原子置为「待打扫(3)」，仅当当前为「已入住(1)」才允许迁移。
     *
     * @return 影响行数：1 成功；0 床位已非在住（并发/重复提交）
     */
    @Update("update bed set bed_status = 3, update_time = #{updateTime}, update_by = #{updateBy} " +
            "where id = #{bedId} and bed_status = 1")
    int pendingCleanBed(@Param("bedId") Long bedId,
                        @Param("updateTime") LocalDateTime updateTime,
                        @Param("updateBy") Long updateBy);

    /**
     * FR-3.27：清洁确认后原子恢复「空闲(0)」，仅当当前为「待打扫(3)」才允许迁移。
     *
     * @return 影响行数：1 成功；0 床位已非待打扫（并发/重复确认）
     */
    @Update("update bed set bed_status = 0, update_time = #{updateTime}, update_by = #{updateBy} " +
            "where id = #{bedId} and bed_status = 3")
    int cleanBed(@Param("bedId") Long bedId,
                 @Param("updateTime") LocalDateTime updateTime,
                 @Param("updateBy") Long updateBy);
}

