package com.xfyl.entity;

import com.xfyl.base.BaseEntity;
import com.xfyl.vo.BedVo;
import com.xfyl.vo.DeviceVo;
import com.xfyl.vo.RoomVo;
import com.xfyl.vo.retreat.ElderVo;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.List;

/**
 * 客户老人关联实体类
 */
@Data
public class MemberElder extends BaseEntity {

    /**
     * 客户id
     */
    private Long memberId;

    /**
     * 老人id
     */
    private Long elderId;

    private ElderVo elderVo;

    private BedVo bedVo;

    private RoomVo roomVo;

    @ApiModelProperty(value = "绑定的智能设备id列表")
    private List<DeviceVo> deviceVos;


}

