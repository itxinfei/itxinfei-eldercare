package com.itxinfei.xfyl.service;


import com.itxinfei.xfyl.base.ResponseResult;
import com.itxinfei.xfyl.dto.ApplicationsDto;
import com.itxinfei.xfyl.vo.ApplicationsVo;

/**
* <p>
* applications Service 接口
* </p>
*
* @author xfyl
*/
public interface ApplicationsService {

    /**
     * 分页查询我的申请
     * @param applicationsDto
     * @return
     */
    ResponseResult<ApplicationsVo> selectByPage(ApplicationsDto applicationsDto);

}