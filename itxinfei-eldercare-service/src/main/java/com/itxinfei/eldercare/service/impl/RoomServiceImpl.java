
package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.json.JSONUtil;
import com.itxinfei.eldercare.constant.Constants;
import com.itxinfei.eldercare.dto.RoomDto;
import com.itxinfei.eldercare.entity.Room;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.RoomMapper;
import com.itxinfei.eldercare.service.BedService;
import com.itxinfei.eldercare.service.RoomService;
import com.itxinfei.eldercare.utils.StringUtils;
import com.itxinfei.eldercare.vo.BedVo;
import com.itxinfei.eldercare.vo.DeviceDataVo;
import com.itxinfei.eldercare.vo.DeviceVo;
import com.itxinfei.eldercare.vo.RoomVo;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class RoomServiceImpl implements RoomService {

    @Autowired
    private RoomMapper roomMapper;

    @Autowired
    private BedService bedService;


    /**
     * 增加房间
     * @param roomDto 房间 dto 对象
     * @return 受影响的行数
     */
    @Override
    public int addRoom(RoomDto roomDto) {
        Room room = new Room();
        BeanUtils.copyProperties(roomDto, room);
        return roomMapper.insert(room);
    }

    /**
     * 删除房间
     * @param id 房间 id
     * @return 受影响的行数
     */
    @Override
    public int deleteRoom(Long id) {
        // 修改点：删除前校验房间下是否有在住床位，有则禁止删除，防止级联孤儿化
        List<BedVo> bedsByRoomId = bedService.getBedsByRoomId(id);
        if (bedsByRoomId != null) {
            boolean hasOccupied = bedsByRoomId.stream()
                    .anyMatch(bed -> Integer.valueOf(1).equals(bed.getBedStatus()));
            if (hasOccupied) {
                throw new BaseException("房间下存在在住床位，不可删除");
            }
        }
        return roomMapper.deleteById(id);
    }

    /**
     * 更新房间信息
     * @param roomDto 房间 dto 对象
     * @return 受影响的行数
     */
    @Override
    public int updateRoom(RoomDto roomDto) {
        Room room = new Room();
        BeanUtils.copyProperties(roomDto, room);
        return roomMapper.updateById(room);
    }

    /**
     * 根据 id 获取房间信息
     * @param id 房间 id
     * @return 房间 dto 对象
     */
    @Override
    public RoomVo getRoom(Long id) {
        Room room = roomMapper.selectById(id);
        // 修改点：房间不存在时直接返回 null，避免 BeanUtils.copyProperties(null, ...) NPE
        if (room == null) {
            return null;
        }
        RoomVo roomVo = new RoomVo();
        // 将房间实体对象拷贝到房间 vo 对象
        BeanUtils.copyProperties(room, roomVo);
        List<BedVo> bedsByRoomId = bedService.getBedsByRoomId(id);
        List<BedVo> bedVos = bedsByRoomId.stream().filter(v -> v.getBedStatus().equals(1)).collect(Collectors.toList());
        roomVo.setBedVoList(bedVos);

        int totalBeds = bedsByRoomId.size();
        int occupiedBeds = 0;
        for (BedVo bedVo : bedsByRoomId) {
            if (ObjectUtil.isNotEmpty(bedVo) && bedVo.getBedStatus() == 1) {
                occupiedBeds++;
            }
        }

        if (occupiedBeds != 0 && totalBeds != 0) {
            double occupancyRate = (double) occupiedBeds / totalBeds;
            roomVo.setOccupancyRate(occupancyRate);
        } else {
            roomVo.setOccupancyRate(0d);
        }

        roomVo.setTotalBeds(totalBeds);
        roomVo.setOccupiedBeds(occupiedBeds);
        return roomVo;
    }

    /**
     * 获取所有房间视图对象
     * @return 房间视图对象列表
     */
    @Override
    public List<RoomVo> getAllRoomVos() {
        List<Room> rooms = roomMapper.selectAll();
        return rooms.stream().map(room -> {
            RoomVo roomVo = new RoomVo();
            // 将房间实体对象拷贝到房间视图对象
            BeanUtils.copyProperties(room, roomVo);

            return roomVo;
        }).collect(Collectors.toList());
    }

    @Autowired
    private RedisTemplate<String, String> redisTemplate;

    /**
     * 根据楼层 id 获取房间视图对象列表
     * @param floorId 楼层 id
     * @return 房间视图对象列表
     */
    @Override
    public List<RoomVo> getRoomsByFloorId(Long floorId) {
       return roomMapper.selectByFloorId(floorId);
    }

    @Override
    public Map<String, Integer> countRoomByTypeName(List<String> collect) {
        if (CollUtil.isEmpty(collect)) {
            return new HashMap<>();
        }
        return roomMapper.countRoomByTypeName(collect);
    }

    @Override
    public List<RoomVo> getRoomsWithDeviceByFloorId(Long floorId) {
        //根据楼层ID查询包含的设备（房间 | 床位）
        List<RoomVo> roomVos = roomMapper.selectByFloorIdWithDevice(floorId);
        // 修改点：P1-10 N+1 优化——原实现在每个设备上逐个 opsForHash().get()（房间×床位×设备 = 数百次 Redis 往返）。
        // 先收集本楼层全部设备 ID，用 multiGet 一次性批量拉取，再按 deviceId 回填，将 N 次往返降为 1 次。
        // 注意：DeviceVo.deviceId 为 String（IoT 设备 ID），Hash field 与之对应。
        // HashOperations.multiGet 的 HK 泛型由调用侧推断，RedisTemplate.opsForHash() 无显式类型时退化为 Object，
        // 故此处用 List<Object>/Map<Object, ...> 以匹配 multiGet(Collection<Object>) 签名。
        List<Object> allDeviceIds = new ArrayList<>();
        roomVos.forEach(roomVo -> {
            if (CollUtil.isNotEmpty(roomVo.getDeviceVos())) {
                roomVo.getDeviceVos().forEach(d -> allDeviceIds.add(d.getDeviceId()));
            }
            if (CollUtil.isNotEmpty(roomVo.getBedVoList())) {
                roomVo.getBedVoList().forEach(bedVo -> {
                    if (CollUtil.isNotEmpty(bedVo.getDeviceVos())) {
                        bedVo.getDeviceVos().forEach(d -> allDeviceIds.add(d.getDeviceId()));
                    }
                });
            }
        });
        // 批量获取设备最后数据（multiGet 保序返回，与 deviceIds 一一对应）
        List<Object> lastDataList = CollUtil.isEmpty(allDeviceIds)
                ? Collections.emptyList()
                : redisTemplate.opsForHash().multiGet(Constants.DEVICE_LASTDATA_CACHE_KEY, allDeviceIds);
        Map<Object, List<DeviceDataVo>> lastDataMap = new HashMap<>();
        for (int i = 0; i < allDeviceIds.size(); i++) {
            Object json = lastDataList.get(i);
            if (json != null && StringUtils.isNotEmpty(String.valueOf(json))) {
                lastDataMap.put(allDeviceIds.get(i), JSONUtil.toList(String.valueOf(json), DeviceDataVo.class));
            }
        }

        return roomVos.stream().map(roomVo -> {
            //获取楼层中的所有房间设备数据
            List<DeviceVo> devices = roomVo.getDeviceVos();
            if (CollUtil.isNotEmpty(devices)) {
                devices.forEach(deviceVo -> {
                    List<DeviceDataVo> list = lastDataMap.get(deviceVo.getDeviceId());
                    if (CollUtil.isEmpty(list)) {
                        return;
                    }
                    deviceVo.setDeviceDataVos(list);
                    deviceVo.getDeviceDataVos().forEach(deviceDataVo -> {
                        if (deviceDataVo.getStatus() > 0) {
                            roomVo.setStatus(2);
                        }
                    });
                });
            }

            //获取楼层中的所有房间中床位的设备数据
            roomVo.getBedVoList().forEach(bedVo -> {
                List<DeviceVo> deviceVos = bedVo.getDeviceVos();
                deviceVos.forEach(deviceVo -> {
                    List<DeviceDataVo> list = lastDataMap.get(deviceVo.getDeviceId());
                    if (CollUtil.isEmpty(list)) {
                        return;
                    }
                    deviceVo.setDeviceDataVos(list);
                    deviceVo.getDeviceDataVos().forEach(deviceDataVo -> {
                        if (deviceDataVo.getStatus() > 0) {
                            bedVo.setStatus(2);
                            roomVo.setStatus(2);
                        }
                    });
                });
            });
            return roomVo;
        }).collect(Collectors.toList());
    }

    @Override
    public List<RoomVo> getRoomsWithNurByFloorId(Long floorId) {
        return roomMapper.selectByFloorIdWithNur(floorId);
    }

    /**
     * 获取所有房间（床位房型）
     * @param floorId
     * @return
     */
    @Override
    public List<RoomVo> getRoomsCheckedByFloorId(Long floorId) {
        return roomMapper.selectRoomsCheckedByFloorId(floorId);
    }
}

