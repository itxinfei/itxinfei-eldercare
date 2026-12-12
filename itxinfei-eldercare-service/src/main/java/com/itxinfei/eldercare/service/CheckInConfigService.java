package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.dto.CheckInConfigDto;
import com.itxinfei.eldercare.entity.CheckInConfig;

/**
* <p>
* check_in_config Service 接口
* </p>
*
* @author itxinfei-eldercare
*/
public interface CheckInConfigService {

    /**
     * 根据老人id查询入住配置
     * @param elderId
     * @return
     */
    CheckInConfig findCurrentConfigByElderId(Long elderId);

    /**
     * 入住选择配置
     *
     * @param checkInConfigDto 入住选择配置
     * @return 受影响的行数
     */
    int checkIn(CheckInConfigDto checkInConfigDto);

    /**
     * 评估定级联动：将护理等级写入老人入住配置。
     * 若已存在入住配置则更新其护理等级，否则预建一条仅含老人id与护理等级的最小配置，
     * 后续由养老顾问在入住配置步骤补全床位、费用等信息。
     *
     * @param elderId         老人id
     * @param nursingLevelId 护理等级id
     */
    void applyNursingLevel(Long elderId, Long nursingLevelId);
}