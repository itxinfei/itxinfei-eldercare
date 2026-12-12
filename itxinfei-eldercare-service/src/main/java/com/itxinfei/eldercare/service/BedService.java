package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.dto.BedDto;
import com.itxinfei.eldercare.vo.BedVo;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 服务接口：BedService（床位管理服务）
 */
public interface BedService {

    /**
     * 添加新的床位
     * @param bed 床位数据传输对象
     */
    void addBed(BedDto bed);

    /**
     * 更新现有的床位
     * @param bed 床位数据传输对象
     */
    void updateBed(BedDto bed);

    /**
     * 通过ID删除床位
     * @param id 床位ID
     */
    void deleteBedById(Long id);

    /**
     * 通过ID检索床位
     * @param id 床位ID
     * @return 床位视图对象
     */
    BedVo getBedById(Long id);

    /**
     * 检索所有床位
     * @return 床位视图对象列表
     */
    List<BedVo> getAllBeds();

    /**
     * 通过房间ID检索床位
     * @param roomId 房间ID
     * @return 床位视图对象列表
     */
    List<BedVo> getBedsByRoomId(Long roomId);

    BedVo getDevice(Long id, Integer type);

    /**
     * 原子预定床位：仅当床位空闲(0)时置为预定中(2)，并发入住只有一个请求成功，防止一床两卖。
     *
     * @param bedId 床位ID
     * @return 1 预定成功；0 床位已非空闲（被并发抢占或已入住/预定）
     */
    int tryOccupyBed(Long bedId, Long operatorId);
}
