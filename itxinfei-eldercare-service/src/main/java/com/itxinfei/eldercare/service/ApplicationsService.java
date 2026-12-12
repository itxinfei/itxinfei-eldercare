package com.itxinfei.eldercare.service;


import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.dto.ApplicationsDto;
import com.itxinfei.eldercare.vo.ApplicationsVo;

/**
* <p>
* applications Service 接口
* </p>
*
* @author itxinfei-eldercare
*/
public interface ApplicationsService {

    /**
     * 分页查询我的申请
     * @param applicationsDto
     * @return
     */
    ResponseResult<ApplicationsVo> selectByPage(ApplicationsDto applicationsDto);

}