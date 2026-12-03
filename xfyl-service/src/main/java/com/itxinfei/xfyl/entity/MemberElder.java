package com.itxinfei.xfyl.entity;

import com.itxinfei.xfyl.base.BaseEntity;
import com.itxinfei.xfyl.vo.BedVo;
import com.itxinfei.xfyl.vo.DeviceVo;
import com.itxinfei.xfyl.vo.RoomVo;
import com.itxinfei.xfyl.vo.retreat.ElderVo;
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

